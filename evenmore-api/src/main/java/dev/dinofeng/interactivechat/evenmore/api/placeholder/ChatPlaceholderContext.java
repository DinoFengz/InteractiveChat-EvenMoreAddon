/*
 * This file is part of InteractiveChat-EvenMoreAddon.
 *
 * Copyright (C) 2026. DinoFeng
 * Copyright (C) 2026. Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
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
