package com.timesteal.smp.config;

import com.timesteal.smp.TimeStealSMPPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Loads messages.yml and renders MiniMessage with safe, unparsed placeholders.
 * Never trust player names/lore as MiniMessage input.
 */
public final class Messages {

    private static final String DEFAULT_PREFIX = "<gradient:#00d4ff:#7b2ff7><bold>Timesteal</bold></gradient> <dark_gray>»</dark_gray> ";
    private static final Pattern LEFTOVER_PLACEHOLDER = Pattern.compile("\\{([A-Za-z0-9_-]+)}");

    private final TimeStealSMPPlugin plugin;
    private final MiniMessage miniMessage = MiniMessage.miniMessage();
    private YamlConfiguration file;
    private YamlConfiguration defaults;
    private String prefix;

    public Messages(TimeStealSMPPlugin plugin) {
        this.plugin = plugin;
        File messagesFile = new File(plugin.getDataFolder(), "messages.yml");
        if (!messagesFile.exists()) {
            plugin.saveResource("messages.yml", false);
        }
        reload();
    }

    public void reload() {
        File messagesFile = new File(plugin.getDataFolder(), "messages.yml");
        this.file = YamlConfiguration.loadConfiguration(messagesFile);
        this.defaults = loadDefaults();
        String loaded = file.getString("prefix", defaults.getString("prefix", DEFAULT_PREFIX));
        this.prefix = loaded == null ? DEFAULT_PREFIX : loaded;
    }

    /**
     * Loads the copy bundled in the jar so server owners can keep an older
     * messages.yml while new keys still resolve after a plugin update.
     */
    private YamlConfiguration loadDefaults() {
        try (InputStream stream = plugin.getResource("messages.yml")) {
            if (stream != null) {
                return YamlConfiguration.loadConfiguration(
                        new InputStreamReader(stream, StandardCharsets.UTF_8));
            }
        } catch (IOException exception) {
            plugin.getLogger().warning("Could not read bundled messages.yml: " + exception.getMessage());
        }
        return new YamlConfiguration();
    }

    public String raw(String key) {
        String value = file.getString(key);
        if (value == null) {
            value = defaults.getString(key);
        }
        if (value == null) {
            plugin.getLogger().fine("Missing message key: " + key);
            return key;
        }
        return value;
    }

    public List<String> rawList(String key) {
        List<String> list = file.getStringList(key);
        if (list.isEmpty()) {
            String single = file.getString(key);
            if (single != null) {
                return List.of(single);
            }
        }
        if (list.isEmpty()) {
            list = defaults.getStringList(key);
        }
        if (list.isEmpty()) {
            String single = defaults.getString(key);
            if (single != null) {
                return List.of(single);
            }
        }
        return list;
    }

    public Component prefix() {
        return miniMessage.deserialize(prefix);
    }

    /**
     * Renders a template with unparsed (tag-safe) placeholder values.
     *
     * <p>Templates use the legacy {@code {name}} placeholder syntax. MiniMessage
     * resolvers can only replace tags such as {@code <name>}, so every supplied
     * key is first rewritten to a tag and then bound with {@link Placeholder#unparsed}.
     * Player names, custom item text, etc. can therefore never inject MiniMessage.</p>
     */
    public Component parse(String template, Map<String, String> placeholders) {
        return render(template, placeholders, false);
    }

    /**
     * Renders a template where placeholder values are trusted MiniMessage
     * (for example internal color tags). Only use this for plugin-generated values.
     */
    public Component parseParsed(String template, Map<String, String> placeholders) {
        return render(template, placeholders, true);
    }

    private Component render(String template,
                             Map<String, String> placeholders,
                             boolean parseValues) {
        if (template == null) {
            return Component.empty();
        }
        if (placeholders == null || placeholders.isEmpty()) {
            return miniMessage.deserialize(removeUnresolved(template, template));
        }

        String normalized = template;
        List<TagResolver> resolvers = new ArrayList<>(placeholders.size());
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            String key = entry.getKey();
            String value = entry.getValue() == null ? "" : entry.getValue();
            normalized = normalized.replace("{" + key + "}", "<" + key + ">");
            resolvers.add(parseValues
                    ? Placeholder.parsed(key, value)
                    : Placeholder.unparsed(key, value));
        }
        normalized = removeUnresolved(normalized, template);
        return miniMessage.deserialize(normalized, TagResolver.resolver(resolvers));
    }

    /**
     * Safety net: if a template references a placeholder that was not supplied,
     * strip the raw braces instead of showing {@code {name}} to players. A warning
     * is logged so the missing context can be fixed.
     */
    private String removeUnresolved(String template, String original) {
        Matcher matcher = LEFTOVER_PLACEHOLDER.matcher(template);
        if (!matcher.find()) {
            return template;
        }
        plugin.getLogger().warning(
                "Unresolved message placeholder {" + matcher.group(1)
                        + "} in template: " + original);
        StringBuffer output = new StringBuffer();
        do {
            matcher.appendReplacement(output, "");
        } while (matcher.find());
        matcher.appendTail(output);
        return output.toString();
    }

    public Component component(String key) {
        return parse(raw(key), Map.of());
    }

    public Component component(String key, Map<String, String> placeholders) {
        return parse(raw(key), placeholders);
    }

    public Component componentParsed(String key, Map<String, String> placeholders) {
        return parseParsed(raw(key), placeholders);
    }

    public Component prefixed(String key, Map<String, String> placeholders) {
        return prefix().append(parse(raw(key), placeholders));
    }

    public void send(CommandSender sender, String key) {
        sender.sendMessage(prefixed(key, Map.of()));
    }

    public void send(CommandSender sender, String key, Map<String, String> placeholders) {
        sender.sendMessage(prefixed(key, placeholders));
    }

    /** Send without the configured prefix (used for GUI/raw broadcasts). */
    public void sendRaw(CommandSender sender, String key, Map<String, String> placeholders) {
        sender.sendMessage(component(key, placeholders));
    }

    public void sendList(CommandSender sender, String key) {
        for (String line : rawList(key)) {
            sender.sendMessage(parse(line, Map.of()));
        }
    }
}
