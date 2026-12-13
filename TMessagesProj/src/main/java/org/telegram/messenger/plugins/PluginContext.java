package org.telegram.messenger.plugins;

import android.content.SharedPreferences;

/** Services a plugin may use while running inside The Gram. */
public interface PluginContext {

    int accountNum();

    /** Sends a text message to the given dialog as the current user. */
    void sendMessage(long chatId, String text);

    void toast(String text);

    /** Per-plugin private preferences (namespaced by plugin id). */
    SharedPreferences prefs();

    void log(String message);
}
