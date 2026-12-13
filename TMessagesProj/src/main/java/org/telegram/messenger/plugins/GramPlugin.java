package org.telegram.messenger.plugins;

/**
 * Public plugin API of The Gram.
 *
 * A plugin is a class implementing this interface. Built-in plugins live in
 * the app itself; external plugins are .jar/.dex files placed into the app's
 * plugins directory (files/thegram_plugins) containing a
 * "thegram-plugin.properties" file with the entry point:
 *     main=com.example.MyPlugin
 *
 * All callbacks are invoked on the thread that sends/receives the message;
 * implementations must be fast and must not block. Exceptions thrown by a
 * plugin are caught by {@link PluginManager} and never break the messenger.
 */
public interface GramPlugin {

    /** Stable unique identifier, lowercase letters/digits/underscore. */
    String id();

    String name();

    String version();

    String description();

    /** Called when the plugin is enabled. */
    default void onLoad(PluginContext ctx) {
    }

    /** Called when the plugin is disabled. */
    default void onUnload(PluginContext ctx) {
    }

    /**
     * Called for every outgoing text message before it is sent.
     * Return a non-null string to replace the message text, or null to keep it.
     */
    default String onOutgoingMessage(PluginContext ctx, PluginMessageEvent event) {
        return null;
    }

    /**
     * Called for every incoming text message.
     * Return a non-null string to send an automatic reply to the same chat.
     */
    default String onIncomingMessage(PluginContext ctx, PluginMessageEvent event) {
        return null;
    }

    /**
     * Called when the user sends a "/command args" text message
     * (and onOutgoingMessage was not overridden to handle it first).
     * Return a non-null string to send it as the reply instead of the command,
     * or null if this plugin does not handle the command.
     */
    default String onCommand(PluginContext ctx, PluginMessageEvent event, String command, String args) {
        return null;
    }
}
