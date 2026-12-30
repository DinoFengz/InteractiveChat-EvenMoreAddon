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

import org.bukkit.inventory.Inventory;

import java.awt.Color;
import java.util.Collections;
import java.util.List;

/**
 * Result produced by a {@link ChatPlaceholderProvider}.
 * Supports in-game hover/click/GUI snapshot and optional Discord embed inventory rendering.
 */
public final class PlaceholderResult {

    private final String displayText;
    private final List<String> hoverLines;
    private final Inventory previewInventory;
    private final String previewTitle;
    private final Color discordEmbedColor;
    private final String discordDescription;

    private PlaceholderResult(Builder builder) {
        this.displayText = builder.displayText;
        this.hoverLines = builder.hoverLines == null ? Collections.emptyList() : Collections.unmodifiableList(builder.hoverLines);
        this.previewInventory = builder.previewInventory;
        this.previewTitle = builder.previewTitle;
        this.discordEmbedColor = builder.discordEmbedColor;
        this.discordDescription = builder.discordDescription;
    }

    public String getDisplayText() {
        return displayText;
    }

    public List<String> getHoverLines() {
        return hoverLines;
    }

    public Inventory getPreviewInventory() {
        return previewInventory;
    }

    public String getPreviewTitle() {
        return previewTitle;
    }

    public Color getDiscordEmbedColor() {
        return discordEmbedColor;
    }

    public String getDiscordDescription() {
        return discordDescription;
    }

    public static Builder builder(String displayText) {
        return new Builder(displayText);
    }

    public static final class Builder {
        private final String displayText;
        private List<String> hoverLines = Collections.emptyList();
        private Inventory previewInventory;
        private String previewTitle;
        private Color discordEmbedColor = new Color(85, 255, 255);
        private String discordDescription;

        private Builder(String displayText) {
            this.displayText = displayText;
        }

        public Builder hoverLines(List<String> hoverLines) {
            this.hoverLines = hoverLines;
            return this;
        }

        public Builder previewInventory(Inventory inventory, String title) {
            this.previewInventory = inventory;
            this.previewTitle = title;
            return this;
        }

        public Builder discordEmbedColor(Color color) {
            this.discordEmbedColor = color;
            return this;
        }

        public Builder discordDescription(String description) {
            this.discordDescription = description;
            return this;
        }

        public PlaceholderResult build() {
            return new PlaceholderResult(this);
        }
    }

}
