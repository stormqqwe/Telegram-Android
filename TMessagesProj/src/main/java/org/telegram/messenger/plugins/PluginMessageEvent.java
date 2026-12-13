package org.telegram.messenger.plugins;

/** Immutable descriptor of a message passed through the plugin pipeline. */
public class PluginMessageEvent {

    public final int accountNum;
    /** Dialog id (user id, -chat id or channel id), same id Telegram uses internally. */
    public final long chatId;
    public final String text;
    public final boolean outgoing;

    public PluginMessageEvent(int accountNum, long chatId, String text, boolean outgoing) {
        this.accountNum = accountNum;
        this.chatId = chatId;
        this.text = text;
        this.outgoing = outgoing;
    }
}
