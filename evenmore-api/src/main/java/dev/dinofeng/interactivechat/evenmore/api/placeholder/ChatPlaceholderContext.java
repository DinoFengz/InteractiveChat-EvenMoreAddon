package dev.dinofeng.interactivechat.evenmore.api.placeholder;

import org.bukkit.entity.Player;

import java.util.UUID;
import java.util.regex.Matcher;

/**
 * Context passed to a {@link ChatPlaceholderProvider} when a placeholder matches in chat.
 */
public final class ChatPlaceholderContext {

    private final UUID senderUuid;
    private final String senderName;
    private final Player onlineSender;
    private final Matcher matcher;
    private final boolean forDiscord;

    public ChatPlaceholderContext(UUID senderUuid, String senderName, Player onlineSender, Matcher matcher, boolean forDiscord) {
        this.senderUuid = senderUuid;
        this.senderName = senderName;
        this.onlineSender = onlineSender;
        this.matcher = matcher;
        this.forDiscord = forDiscord;
    }

    public UUID getSenderUuid() {
        return senderUuid;
    }

    public String getSenderName() {
        return senderName;
    }

    public Player getOnlineSender() {
        return onlineSender;
    }

    public Matcher getMatcher() {
        return matcher;
    }

    public boolean isForDiscord() {
        return forDiscord;
    }

    public String group(int index) {
        return matcher.group(index);
    }

}
