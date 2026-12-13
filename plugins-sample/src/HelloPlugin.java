package com.thegram.plugin;

import org.telegram.messenger.plugins.GramPlugin;
import org.telegram.messenger.plugins.PluginContext;
import org.telegram.messenger.plugins.PluginMessageEvent;

/**
 * Sample external The Gram plugin.
 *
 * Build to hello-plugin.jar:
 *   javac -cp <thegram-plugin-api-classes>:<android.jar> -d classes src/HelloPlugin.java
 *   d8 --lib <android.jar> --output dexdir classes
 *   jar cf hello-plugin.jar -C dexdir classes.dex thegram-plugin.properties dir
 * then import the .jar in The Gram: Settings -> Плагины The Gram.
 */
public class HelloPlugin implements GramPlugin {

    @Override
    public String id() {
        return "hello";
    }

    @Override
    public String name() {
        return "Привет";
    }

    @Override
    public String version() {
        return "1.0";
    }

    @Override
    public String description() {
        return "Демо-плагин: команда /hello.";
    }

    @Override
    public void onLoad(PluginContext ctx) {
        ctx.toast("Плагин «Привет» загружен");
        ctx.log("hello plugin loaded");
    }

    @Override
    public String onCommand(PluginContext ctx, PluginMessageEvent event, String command, String args) {
        if ("hello".equals(command) || "привет".equals(command)) {
            return "Привет из внешнего плагина! 👋";
        }
        return null;
    }
}
