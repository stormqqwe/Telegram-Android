package org.telegram.ui;

import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.plugins.GramPlugin;
import org.telegram.messenger.plugins.PluginManager;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.Switch;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.List;

/**
 * The Gram plugins screen: enable/disable built-in and external plugins,
 * import new ones from .jar files.
 */
public class PluginsActivity extends BaseFragment {

    private static final int REQUEST_IMPORT_PLUGIN = 771;

    private FrameLayout contentView;
    private LinearLayout listContainer;

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        simpleActionBar.setBackButtonImage(R.drawable.ic_ab_back);
        simpleActionBar.setTitle("Плагины The Gram");
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                }
            }
        });

        contentView = new FrameLayout(context);
        contentView.setBackgroundColor(getThemedColor(Theme.key_windowBackgroundWhite));

        ScrollView scrollView = new ScrollView(context);
        scrollView.setFillViewport(true);
        listContainer = new LinearLayout(context);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        scrollView.addView(listContainer, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        contentView.addView(scrollView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        rebuildList();
        return contentView;
    }

    private PluginManager manager() {
        return PluginManager.getInstance(UserConfig.selectedAccount);
    }

    private void rebuildList() {
        if (listContainer == null) {
            return;
        }
        listContainer.removeAllViews();
        Context context = listContainer.getContext();

        TextView hint = new TextView(context);
        hint.setText("Плагины добавляют команды в чатах: /dice, /quote, /calc, /echo, /weather и /plugins. Переключайте их ниже; внешние плагины — .jar файлы с thegram-plugin.properties (main=<класс>).");
        hint.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
        hint.setTextColor(getThemedColor(Theme.key_windowBackgroundWhiteGrayText));
        hint.setPadding(dp(18), dp(16), dp(18), dp(8));
        listContainer.addView(hint);

        List<GramPlugin> plugins = manager().getPlugins();
        for (final GramPlugin plugin : plugins) {
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(18), dp(10), dp(18), dp(10));

            LinearLayout texts = new LinearLayout(context);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView name = new TextView(context);
            name.setText(plugin.name() + "  ·  v" + plugin.version() + (manager().isExternal(plugin.id()) ? "  ·  внешний" : ""));
            name.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
            name.setTypeface(Typeface.DEFAULT_BOLD);
            name.setTextColor(getThemedColor(Theme.key_windowBackgroundWhiteBlackText));
            texts.addView(name);

            TextView description = new TextView(context);
            description.setText(plugin.description());
            description.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13);
            description.setTextColor(getThemedColor(Theme.key_windowBackgroundWhiteGrayText));
            description.setPadding(0, dp(2), 0, 0);
            texts.addView(description);
            row.addView(texts);

            final Switch switchView = new Switch(context);
            switchView.setColors(Theme.key_switchTrack, Theme.key_switchTrackChecked, Theme.key_windowBackgroundWhite, Theme.key_windowBackgroundWhite);
            switchView.setChecked(manager().isEnabled(plugin.id()), false);
            switchView.setOnCheckedChangeListener((view, checked) -> manager().setEnabled(plugin.id(), checked));
            LinearLayout.LayoutParams switchParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            switchParams.leftMargin = dp(12);
            row.addView(switchView, switchParams);

            if (manager().isExternal(plugin.id())) {
                TextView delete = new TextView(context);
                delete.setText("Удалить");
                delete.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14);
                delete.setTextColor(0xFFE53935);
                delete.setPadding(dp(12), dp(8), 0, dp(8));
                delete.setOnClickListener(v -> {
                    manager().removeExternalPlugin(plugin.id());
                    rebuildList();
                });
                row.addView(delete);
            }
            listContainer.addView(row);

            View divider = new View(context);
            divider.setBackgroundColor(getThemedColor(Theme.key_divider));
            LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
            dividerParams.leftMargin = dp(18);
            listContainer.addView(divider, dividerParams);
        }

        TextView importButton = new TextView(context);
        importButton.setText("Импортировать плагин (.jar)");
        importButton.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 16);
        importButton.setTypeface(Typeface.DEFAULT_BOLD);
        importButton.setTextColor(getThemedColor(Theme.key_windowBackgroundWhiteBlueText));
        importButton.setGravity(Gravity.CENTER);
        importButton.setPadding(dp(18), dp(20), dp(18), dp(28));
        importButton.setClickable(true);
        importButton.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.setType("*/*");
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/java-archive", "application/x-java-archive", "application/octet-stream", "application/zip"});
            try {
                startActivityForResult(intent, REQUEST_IMPORT_PLUGIN);
            } catch (Exception e) {
                FileLog.e(e);
                showMessage("Не удалось открыть выбор файла");
            }
        });
        listContainer.addView(importButton);
    }

    private void showMessage(String text) {
        if (getParentActivity() != null) {
            AndroidUtilities.runOnUIThread(() -> {
                try {
                    android.widget.Toast.makeText(getParentActivity(), text, android.widget.Toast.LENGTH_LONG).show();
                } catch (Exception ignore) {
                }
            });
        }
    }

    private static int dp(int value) {
        return AndroidUtilities.dp(value);
    }

    @Override
    public void onActivityResultFragment(int requestCode, int resultCode, Intent data) {
        super.onActivityResultFragment(requestCode, resultCode, data);
        if (requestCode != REQUEST_IMPORT_PLUGIN || data == null || data.getData() == null) {
            return;
        }
        Uri uri = data.getData();
        try {
            Context context = getParentActivity();
            if (context == null) {
                return;
            }
            String name = "plugin_import.jar";
            try (android.database.Cursor cursor = context.getContentResolver().query(uri, null, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                    if (index >= 0) {
                        String display = cursor.getString(index);
                        if (!TextUtils.isEmpty(display)) {
                            name = display;
                        }
                    }
                }
            }
            File temp = new File(context.getCacheDir(), name.replaceAll("[^A-Za-z0-9._-]", "_"));
            try (InputStream in = context.getContentResolver().openInputStream(uri); FileOutputStream out = new FileOutputStream(temp)) {
                byte[] buffer = new byte[8192];
                int read;
                while (in != null && (read = in.read(buffer)) > 0) {
                    out.write(buffer, 0, read);
                }
            }
            boolean ok = manager().importPlugin(temp);
            //noinspection ResultOfMethodCallIgnored
            temp.delete();
            showMessage(ok ? "Плагин импортирован" : "Не удалось загрузить плагин: нужен .jar с thegram-plugin.properties");
            rebuildList();
        } catch (Exception e) {
            FileLog.e(e);
            showMessage("Ошибка импорта плагина");
        }
    }
}
