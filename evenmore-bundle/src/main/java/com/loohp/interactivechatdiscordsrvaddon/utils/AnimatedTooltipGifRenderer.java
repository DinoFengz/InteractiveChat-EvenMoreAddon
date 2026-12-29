/*
 * This file is part of InteractiveChatDiscordSrvAddonPlus.
 *
 * Copyright (C) 2020 - 2025. LoohpJames <jamesloohp@gmail.com>
 * Copyright (C) 2020 - 2026. Contributors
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

package com.loohp.interactivechatdiscordsrvaddon.utils;

import com.loohp.interactivechat.libs.net.kyori.adventure.text.Component;
import com.loohp.interactivechatdiscordsrvaddon.InteractiveChatDiscordSrvAddon;
import com.loohp.interactivechatdiscordsrvaddon.graphics.ImageGeneration;
import com.loohp.interactivechatdiscordsrvaddon.graphics.ImageUtils;
import com.loohp.interactivechatdiscordsrvaddon.nms.NMSAddon;
import com.loohp.interactivechatdiscordsrvaddon.objectholders.ToolTipComponent;
import com.loohp.interactivechatdiscordsrvaddon.resources.fonts.MinecraftFont;
import com.madgag.gif.fmsware.AnimatedGifEncoder;
import org.bukkit.inventory.ItemStack;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.IntFunction;

public final class AnimatedTooltipGifRenderer {

    private static final Color TRANSPARENT_CHROMA = new Color(1, 2, 3);

    private AnimatedTooltipGifRenderer() {
    }

    public static final class RenderedAttachment {
        private final String extension;
        private final byte[] data;

        public RenderedAttachment(String extension, byte[] data) {
            this.extension = extension;
            this.data = data;
        }

        public String getExtension() {
            return extension;
        }

        public byte[] getData() {
            return data;
        }

        public boolean isGif() {
            return "gif".equalsIgnoreCase(extension);
        }
    }

    public static RenderedAttachment renderItemTooltip(
            List<ToolTipComponent<?>> toolTipComponents,
            ItemStack item,
            Function<BufferedImage, BufferedImage> postProcessor
    ) throws IOException {
        boolean shouldAnimate = InteractiveChatDiscordSrvAddon.plugin != null
                && InteractiveChatDiscordSrvAddon.plugin.animatedGifEnabled
                && InteractiveChatDiscordSrvAddon.plugin.animatedGifObfuscatedText
                && AnimationDetector.hasAnimatedContent(toolTipComponents, item);

        if (shouldAnimate) {
            int frameCount = Math.max(2, InteractiveChatDiscordSrvAddon.plugin.animatedGifFrames);
            int delayMs = Math.max(20, InteractiveChatDiscordSrvAddon.plugin.animatedGifFrameDelayMs);
            int maxSize = Math.max(65536, InteractiveChatDiscordSrvAddon.plugin.animatedGifMaxFileSizeBytes);
            RenderedAttachment gif = tryRenderGif(frameCount, delayMs, maxSize, frameIndex -> {
                BufferedImage frame = ImageGeneration.getToolTipImage(toolTipComponents, NMSAddon.getInstance().getCustomTooltipResourceLocation(item));
                return postProcessor != null ? postProcessor.apply(frame) : frame;
            });
            if (gif != null) {
                return gif;
            }
        }

        BufferedImage staticImage = ImageGeneration.getToolTipImage(toolTipComponents, NMSAddon.getInstance().getCustomTooltipResourceLocation(item));
        if (postProcessor != null) {
            staticImage = postProcessor.apply(staticImage);
        }
        return new RenderedAttachment("png", ImageUtils.toArray(staticImage));
    }

    public static RenderedAttachment renderComponentTooltip(Component print, boolean allowLineBreaks) throws IOException {
        boolean shouldAnimate = InteractiveChatDiscordSrvAddon.plugin != null
                && InteractiveChatDiscordSrvAddon.plugin.animatedGifEnabled
                && InteractiveChatDiscordSrvAddon.plugin.animatedGifObfuscatedText
                && AnimationDetector.hasAnimatedContent(print);

        if (shouldAnimate) {
            int frameCount = Math.max(2, InteractiveChatDiscordSrvAddon.plugin.animatedGifFrames);
            int delayMs = Math.max(20, InteractiveChatDiscordSrvAddon.plugin.animatedGifFrameDelayMs);
            int maxSize = Math.max(65536, InteractiveChatDiscordSrvAddon.plugin.animatedGifMaxFileSizeBytes);
            RenderedAttachment gif = tryRenderGif(frameCount, delayMs, maxSize,
                    frameIndex -> ImageGeneration.getToolTipImage(print, allowLineBreaks, null));
            if (gif != null) {
                return gif;
            }
        }

        BufferedImage staticImage = ImageGeneration.getToolTipImage(print, allowLineBreaks, null);
        return new RenderedAttachment("png", ImageUtils.toArray(staticImage));
    }

    public static RenderedAttachment tryRenderGif(int frameCount, int delayMs, int maxFileSizeBytes, IntFunction<BufferedImage> frameSupplier) {
        List<BufferedImage> frames = new ArrayList<>(frameCount);
        MinecraftFont.setAnimatedFrameMode(true);
        try {
            for (int i = 0; i < frameCount; i++) {
                BufferedImage raw = frameSupplier.apply(i);
                if (raw != null) {
                    frames.add(raw);
                }
            }
        } catch (Throwable ignored) {
            return null;
        } finally {
            MinecraftFont.setAnimatedFrameMode(false);
        }

        if (frames.isEmpty()) {
            return null;
        }

        try {
            byte[] gifBytes = encodeGif(frames, delayMs);
            if (gifBytes != null && gifBytes.length > 0 && gifBytes.length <= maxFileSizeBytes) {
                return new RenderedAttachment("gif", gifBytes);
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    public static byte[] encodeGif(List<BufferedImage> frames, int delayMs) {
        if (frames == null || frames.isEmpty()) {
            return new byte[0];
        }
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        AnimatedGifEncoder encoder = new AnimatedGifEncoder();
        encoder.start(baos);
        encoder.setRepeat(0);
        encoder.setDelay(delayMs);
        encoder.setDispose(2);
        encoder.setTransparent(TRANSPARENT_CHROMA);
        encoder.setQuality(10);

        int targetW = frames.get(0).getWidth();
        int targetH = frames.get(0).getHeight();

        for (BufferedImage src : frames) {
            BufferedImage prepared = prepareFrameForGif(src, targetW, targetH);
            encoder.addFrame(prepared);
        }

        if (!encoder.finish()) {
            return null;
        }
        return baos.toByteArray();
    }

    private static BufferedImage prepareFrameForGif(BufferedImage src, int width, int height) {
        BufferedImage rgb = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = rgb.createGraphics();
        g.setColor(TRANSPARENT_CHROMA);
        g.fillRect(0, 0, width, height);
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return rgb;
    }

}
