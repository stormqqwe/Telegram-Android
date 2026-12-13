package org.telegram.messenger.plugins;

import android.content.Context;
import android.content.SharedPreferences;
import android.widget.Toast;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.SendMessagesHelper;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

import dalvik.system.DexClassLoader;

/**
 * Registry, lifecycle and dispatch for The Gram plugins.
 *
 * Hooks into the messenger in three places:
 *  - outgoing text messages (SendMessagesHelper.sendMessage),
 *  - incoming text messages (NotificationCenter.didReceiveNewMessages),
 *  - "/command" texts handled by plugins instead of being sent as-is.
 *
 * Enabled state is persisted in the "thegram_plugins" preferences.
 */
public class PluginManager implements NotificationCenter.NotificationCenterDelegate {

    private static final String PREFS = "thegram_plugins";
    private static final String PLUGINS_DIR = "thegram_plugins";
    private static final Map<Integer, PluginManager> INSTANCES = new HashMap<>();

    public static PluginManager getInstance(int accountNum) {
        synchronized (INSTANCES) {
            PluginManager manager = INSTANCES.get(accountNum);
            if (manager == null) {
                manager = new PluginManager(accountNum);
                INSTANCES.put(accountNum, manager);
            }
            return manager;
        }
    }

    private final int accountNum;
    private final Map<String, GramPlugin> plugins = new LinkedHashMap<>();
    private final Map<String, File> externalFiles = new HashMap<>();
    private final Set<String> enabled = new HashSet<>();
    private final ThreadLocal<Boolean> dispatching = new ThreadLocal<>();

    private Context context;
    private SharedPreferences prefs;
    private boolean initialized;

    private PluginManager(int accountNum) {
        this.accountNum = accountNum;
    }

    public synchronized void init(Context appContext) {
        if (initialized || appContext == null) {
            return;
        }
        initialized = true;
        context = appContext.getApplicationContext();
        prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);

        for (GramPlugin plugin : BuiltinPlugins.all()) {
            register(plugin, null);
        }
        loadExternalPlugins();

        NotificationCenter.getInstance(accountNum).addObserver(this, NotificationCenter.didReceiveNewMessages);
    }

    public List<GramPlugin> getPlugins() {
        synchronized (plugins) {
            return Collections.unmodifiableList(new ArrayList<>(plugins.values()));
        }
    }

    public boolean isEnabled(String pluginId) {
        return enabled.contains(pluginId);
    }

    public boolean isExternal(String pluginId) {
        return externalFiles.containsKey(pluginId);
    }

    public void setEnabled(String pluginId, boolean enable) {
        GramPlugin plugin;
        synchronized (plugins) {
            plugin = plugins.get(pluginId);
        }
        if (plugin == null) {
            return;
        }
        if (enable) {
            enabled.add(pluginId);
            safeOnLoad(plugin);
        } else {
            enabled.remove(pluginId);
            try {
                plugin.onUnload(contextFor(plugin));
            } catch (Exception e) {
                FileLog.e(e);
            }
        }
        prefs.edit().putBoolean(pluginId, enable).apply();
    }

    public boolean removeExternalPlugin(String pluginId) {
        File file = externalFiles.get(pluginId);
        GramPlugin removed;
        synchronized (plugins) {
            removed = plugins.remove(pluginId);
        }
        enabled.remove(pluginId);
        if (prefs != null) {
            prefs.edit().remove(pluginId).apply();
        }
        if (removed != null) {
            try {
                removed.onUnload(contextFor(removed));
            } catch (Exception e) {
                FileLog.e(e);
            }
        }
        externalFiles.remove(pluginId);
        return file != null && file.delete();
    }

    /**
     * Imports an external .jar plugin: copies it into the plugins directory
     * and loads it. Returns true on success.
     */
    public synchronized boolean importPlugin(File source) {
        if (context == null || source == null || !source.exists()) {
            return false;
        }
        try {
            File dir = pluginsDir();
            if (dir == null) {
                return false;
            }
            String base = source.getName().replaceAll("[^A-Za-z0-9._-]", "_");
            if (!base.toLowerCase().endsWith(".jar") && !base.toLowerCase().endsWith(".dex")) {
                base += ".jar";
            }
            File dest = new File(dir, base);
            try (InputStream in = new FileInputStream(source); FileOutputStream out = new FileOutputStream(dest)) {
                byte[] buffer = new byte[8192];
                int read;
                while ((read = in.read(buffer)) > 0) {
                    out.write(buffer, 0, read);
                }
            }
            GramPlugin plugin = loadFromFile(dest);
            return plugin != null;
        } catch (Exception e) {
            FileLog.e(e);
            return false;
        }
    }

    private File pluginsDir() {
        if (context == null) {
            return null;
        }
        File dir = new File(context.getFilesDir(), PLUGINS_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir.isDirectory() ? dir : null;
    }

    private void loadExternalPlugins() {
        File dir = pluginsDir();
        if (dir == null) {
            return;
        }
        File[] files = dir.listFiles((d, name) -> name.toLowerCase().endsWith(".jar") || name.toLowerCase().endsWith(".dex"));
        if (files == null) {
            return;
        }
        for (File file : files) {
            try {
                loadFromFile(file);
            } catch (Exception e) {
                FileLog.e(e);
            }
        }
    }

    private GramPlugin loadFromFile(File file) throws Exception {
        String mainClass = null;
        if (file.getName().toLowerCase().endsWith(".jar")) {
            try (JarFile jar = new JarFile(file)) {
                JarEntry entry = jar.getJarEntry("thegram-plugin.properties");
                if (entry == null) {
                    FileLog.e("thegram: " + file.getName() + " has no thegram-plugin.properties");
                    return null;
                }
                Properties properties = new Properties();
                try (InputStream in = jar.getInputStream(entry)) {
                    properties.load(in);
                }
                mainClass = properties.getProperty("main");
            }
        }
        if (mainClass == null || mainClass.isEmpty()) {
            mainClass = "com.thegram.plugin.Main";
        }
        File optimized = new File(context.getCacheDir(), "thegram_plugin_dex");
        if (!optimized.exists()) {
            optimized.mkdirs();
        }
        DexClassLoader loader = new DexClassLoader(file.getAbsolutePath(), optimized.getAbsolutePath(), null, getClass().getClassLoader());
        Class<?> clazz = Class.forName(mainClass, true, loader);
        Object instance = clazz.newInstance();
        if (!(instance instanceof GramPlugin)) {
            FileLog.e("thegram: " + mainClass + " does not implement GramPlugin");
            return null;
        }
        GramPlugin plugin = (GramPlugin) instance;
        register(plugin, file);
        return plugin;
    }

    private void register(GramPlugin plugin, File externalFile) {
        String id = plugin.id();
        if (id == null || id.isEmpty()) {
            return;
        }
        synchronized (plugins) {
            plugins.put(id, plugin);
        }
        if (externalFile != null) {
            externalFiles.put(id, externalFile);
        }
        boolean enable = prefs != null && prefs.getBoolean(id, !id.equals("autoresponder"));
        if (enable) {
            enabled.add(id);
            safeOnLoad(plugin);
        }
    }

    private void safeOnLoad(GramPlugin plugin) {
        try {
            plugin.onLoad(contextFor(plugin));
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private PluginContext contextFor(final GramPlugin plugin) {
        return new PluginContext() {
            @Override
            public int accountNum() {
                return accountNum;
            }

            @Override
            public void sendMessage(long chatId, String text) {
                PluginManager.this.sendMessage(chatId, text);
            }

            @Override
            public void toast(String text) {
                final String message = text;
                AndroidUtilities.runOnUIThread(() -> {
                    if (context != null) {
                        Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
                    }
                });
            }

            @Override
            public SharedPreferences prefs() {
                return context.getSharedPreferences("thegram_plugin_" + plugin.id(), Context.MODE_PRIVATE);
            }

            @Override
            public void log(String message) {
                FileLog.d("thegram-plugin[" + plugin.id() + "]: " + message);
            }
        };
    }

    public void sendMessage(final long chatId, final String text) {
        if (text == null || text.isEmpty() || context == null) {
            return;
        }
        AndroidUtilities.runOnUIThread(() -> {
            dispatching.set(Boolean.TRUE);
            try {
                SendMessagesHelper.getInstance(accountNum).sendMessage(SendMessagesHelper.SendMessageParams.of(text, chatId));
            } catch (Exception e) {
                FileLog.e(e);
            } finally {
                dispatching.set(Boolean.FALSE);
            }
        });
    }

    /**
     * Outgoing pipeline. Returns the text that should actually be sent:
     * plugin command replies and transformed texts replace the original.
     */
    public String processOutgoing(long chatId, String text) {
        if (text == null || !initialized || Boolean.TRUE.equals(dispatching.get())) {
            return text;
        }
        try {
            PluginMessageEvent event = new PluginMessageEvent(accountNum, chatId, text, true);
            String trimmed = text.trim();
            if (trimmed.startsWith("/")) {
                String body = trimmed.substring(1);
                int space = body.indexOf(' ');
                String command = space >= 0 ? body.substring(0, space) : body;
                String args = space >= 0 ? body.substring(space + 1).trim() : "";
                int at = command.indexOf('@');
                if (at >= 0) {
                    command = command.substring(0, at);
                }
                for (GramPlugin plugin : enabledPlugins()) {
                    String reply = plugin.onCommand(contextFor(plugin), event, command.toLowerCase(), args);
                    if (reply != null && !reply.isEmpty()) {
                        return reply;
                    }
                }
                // unknown command: let Telegram send it as a regular message
                return text;
            }
            String current = text;
            for (GramPlugin plugin : enabledPlugins()) {
                PluginMessageEvent currentEvent = new PluginMessageEvent(accountNum, chatId, current, true);
                String replaced = plugin.onOutgoingMessage(contextFor(plugin), currentEvent);
                if (replaced != null && !replaced.isEmpty()) {
                    current = replaced;
                }
            }
            return current;
        } catch (Exception e) {
            FileLog.e(e);
            return text;
        }
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id != NotificationCenter.didReceiveNewMessages || !initialized || args == null || args.length < 2) {
            return;
        }
        try {
            long dialogId = args[0] instanceof Number ? ((Number) args[0]).longValue() : 0;
            if (dialogId == 0 || !(args[1] instanceof List)) {
                return;
            }
            @SuppressWarnings("unchecked")
            List<MessageObject> messages = (List<MessageObject>) args[1];
            for (MessageObject message : messages) {
                if (message == null || message.messageOwner == null || message.isOut()) {
                    continue;
                }
                String text = message.messageOwner.message;
                if (text == null || text.isEmpty()) {
                    continue;
                }
                PluginMessageEvent event = new PluginMessageEvent(accountNum, dialogId, text, false);
                for (GramPlugin plugin : enabledPlugins()) {
                    String reply = plugin.onIncomingMessage(contextFor(plugin), event);
                    if (reply != null && !reply.isEmpty()) {
                        sendMessage(dialogId, reply);
                        break;
                    }
                }
            }
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    private List<GramPlugin> enabledPlugins() {
        List<GramPlugin> result = new ArrayList<>();
        synchronized (plugins) {
            for (GramPlugin plugin : plugins.values()) {
                if (enabled.contains(plugin.id())) {
                    result.add(plugin);
                }
            }
        }
        return result;
    }
}
