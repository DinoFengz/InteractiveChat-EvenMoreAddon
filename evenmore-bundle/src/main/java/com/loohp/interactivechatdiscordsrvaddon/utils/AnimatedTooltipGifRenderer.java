/*
 * This file is part of InteractiveChat-EvenMoreAddon.
 *
 * Copyright (C) 2020 - 2025. LoohpJames <jamesloohp@gmail.com>
 * Copyright (C) 2020 - 2025. Contributors
 * Copyright (C) 2026. DinoFeng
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
import org.bukkit.inventory.ItemStack;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.image.IndexColorModel;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.function.IntFunction;

/**
 * Renders animated Minecraft tooltips (e.g. &k / <obfuscated>) into flicker-free
 * looping GIFs using a SINGLE deterministic global 256-color palette shared across
 * all frames (eliminating NeuQuant per-frame color twitching) and zero dithering.
 * Heavy GIF encoding runs on a dedicated low-priority async worker pool.
 */
public final class AnimatedTooltipGifRenderer {

    private static final int ALPHA_THRESHOLD = 128;
    private static final int MAX_PALETTE_COLORS = 255; // index 0 reserved for transparency

    private static final AtomicInteger WORKER_SEQ = new AtomicInteger(1);
    private static final ExecutorService GIF_EXECUTOR = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "EvenMoreAddon-GIF-Worker-" + WORKER_SEQ.getAndIncrement());
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });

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

    public static ExecutorService getGifExecutor() {
        return GIF_EXECUTOR;
    }

    public static CompletableFuture<RenderedAttachment> renderItemTooltipAsync(
            List<ToolTipComponent<?>> toolTipComponents,
            ItemStack item,
            Function<BufferedImage, BufferedImage> postProcessor
    ) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return renderItemTooltip(toolTipComponents, item, postProcessor);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }, GIF_EXECUTOR);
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
        int[] fixedBounds = new int[] {-1, 0, 0, 0, 0};
        MinecraftFont.setAnimatedFrameMode(true);
        ImageGeneration.setFixedToolTipBounds(fixedBounds);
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
            ImageGeneration.setFixedToolTipBounds(null);
            MinecraftFont.setAnimatedFrameMode(false);
        }

        if (frames.isEmpty()) {
            return null;
        }

        try {
            byte[] gifBytes = CompletableFuture.supplyAsync(() -> encodeGif(frames, delayMs), GIF_EXECUTOR).get();
            if (gifBytes != null && gifBytes.length > 0 && gifBytes.length <= maxFileSizeBytes) {
                return new RenderedAttachment("gif", gifBytes);
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /**
     * Encodes frames into an infinite-loop GIF89a with ONE deterministic global 256-color
     * palette (zero per-frame NeuQuant shifting, zero dithering noise, fixed disposal).
     */
    public static byte[] encodeGif(List<BufferedImage> frames, int delayMs) {
        if (frames == null || frames.isEmpty()) {
            return new byte[0];
        }

        int targetW = frames.get(0).getWidth();
        int targetH = frames.get(0).getHeight();

        // Normalize all frames to identical ARGB canvas
        List<BufferedImage> normalized = new ArrayList<>(frames.size());
        for (BufferedImage src : frames) {
            BufferedImage argb = new BufferedImage(targetW, targetH, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = argb.createGraphics();
            g.drawImage(src, 0, 0, null);
            g.dispose();
            normalized.add(argb);
        }

        // Build ONE shared deterministic palette across all frames (no flickering!)
        IndexColorModel sharedPalette = buildSharedGlobalPalette(normalized);

        // Zero-box direct-mapped RGB -> palette index cache shared across all frames
        RgbIndexCache rgbCache = new RgbIndexCache();
        int delayCs = Math.max(2, Math.round(delayMs / 10.0f));

        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("gif");
        if (!writers.hasNext()) {
            return null;
        }
        ImageWriter writer = writers.next();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(baos)) {
            writer.setOutput(ios);
            ImageWriteParam param = writer.getDefaultWriteParam();
            IIOMetadata streamMeta = buildStreamMetadata(writer, param, sharedPalette);
            writer.prepareWriteSequence(streamMeta);

            for (int i = 0; i < normalized.size(); i++) {
                BufferedImage indexed = mapToSharedPalette(normalized.get(i), sharedPalette, rgbCache);
                IIOMetadata meta = buildFrameMetadata(writer, param, indexed, sharedPalette, delayCs, i == 0);
                writer.writeToSequence(new IIOImage(indexed, null, meta), param);
            }

            writer.endWriteSequence();
            ios.flush();
            return baos.toByteArray();
        } catch (IOException e) {
            return null;
        } finally {
            writer.dispose();
        }
    }

    private static IIOMetadata buildStreamMetadata(ImageWriter writer, ImageWriteParam param, IndexColorModel palette) throws IOException {
        IIOMetadata streamMeta = writer.getDefaultStreamMetadata(param);
        String formatName = streamMeta.getNativeMetadataFormatName();
        IIOMetadataNode root = (IIOMetadataNode) streamMeta.getAsTree(formatName);

        int mapSize = palette.getMapSize();
        IIOMetadataNode gct = getOrCreateNode(root, "GlobalColorTable");
        while (gct.getFirstChild() != null) {
            gct.removeChild(gct.getFirstChild());
        }
        gct.setAttribute("sizeOfGlobalColorTable", String.valueOf(mapSize));
        gct.setAttribute("backgroundColorIndex", "0");
        gct.setAttribute("sortFlag", "FALSE");

        for (int i = 0; i < mapSize; i++) {
            IIOMetadataNode entry = new IIOMetadataNode("ColorTableEntry");
            entry.setAttribute("index", String.valueOf(i));
            entry.setAttribute("red", String.valueOf(palette.getRed(i)));
            entry.setAttribute("green", String.valueOf(palette.getGreen(i)));
            entry.setAttribute("blue", String.valueOf(palette.getBlue(i)));
            gct.appendChild(entry);
        }

        streamMeta.setFromTree(formatName, root);
        return streamMeta;
    }

    private static IIOMetadata buildFrameMetadata(ImageWriter writer, ImageWriteParam param, BufferedImage indexed, IndexColorModel palette, int delayCs, boolean firstFrame) throws IOException {
        ImageTypeSpecifier typeSpec = ImageTypeSpecifier.createFromRenderedImage(indexed);
        IIOMetadata meta = writer.getDefaultImageMetadata(typeSpec, param);
        String formatName = meta.getNativeMetadataFormatName();
        IIOMetadataNode root = (IIOMetadataNode) meta.getAsTree(formatName);

        // Explicitly write the exact shared palette as LocalColorTable for JDK 8/17/21 compatibility
        int mapSize = palette.getMapSize();
        IIOMetadataNode lct = getOrCreateNode(root, "LocalColorTable");
        while (lct.getFirstChild() != null) {
            lct.removeChild(lct.getFirstChild());
        }
        lct.setAttribute("sizeOfLocalColorTable", String.valueOf(mapSize));
        lct.setAttribute("sortFlag", "FALSE");
        for (int i = 0; i < mapSize; i++) {
            IIOMetadataNode entry = new IIOMetadataNode("ColorTableEntry");
            entry.setAttribute("index", String.valueOf(i));
            entry.setAttribute("red", String.valueOf(palette.getRed(i)));
            entry.setAttribute("green", String.valueOf(palette.getGreen(i)));
            entry.setAttribute("blue", String.valueOf(palette.getBlue(i)));
            lct.appendChild(entry);
        }

        IIOMetadataNode gce = getOrCreateNode(root, "GraphicControlExtension");
        // "restoreToBackgroundColor" causes flashing; "doNotDispose" keeps static pixels rock solid
        gce.setAttribute("disposalMethod", "doNotDispose");
        gce.setAttribute("userInputFlag", "FALSE");
        gce.setAttribute("transparentColorFlag", "TRUE");
        gce.setAttribute("delayTime", String.valueOf(delayCs));
        gce.setAttribute("transparentColorIndex", "0");

        if (firstFrame) {
            IIOMetadataNode appExtensions = getOrCreateNode(root, "ApplicationExtensions");
            IIOMetadataNode netscape = new IIOMetadataNode("ApplicationExtension");
            netscape.setAttribute("applicationID", "NETSCAPE");
            netscape.setAttribute("authenticationCode", "2.0");
            // Infinite loop
            netscape.setUserObject(new byte[] {0x1, 0x0, 0x0});
            appExtensions.appendChild(netscape);
        }

        meta.setFromTree(formatName, root);
        return meta;
    }

    private static IIOMetadataNode getOrCreateNode(IIOMetadataNode root, String name) {
        for (int i = 0; i < root.getLength(); i++) {
            if (root.item(i).getNodeName().equalsIgnoreCase(name)) {
                return (IIOMetadataNode) root.item(i);
            }
        }
        IIOMetadataNode node = new IIOMetadataNode(name);
        root.appendChild(node);
        return node;
    }

    private static final class RgbIndexCache {
        private static final int SIZE = 4096;
        private static final int MASK = SIZE - 1;
        private final int[] keys = new int[SIZE];
        private final byte[] vals = new byte[SIZE];

        RgbIndexCache() {
            java.util.Arrays.fill(keys, -1);
        }

        int get(int rgb) {
            int slot = ((rgb * 0x9E3779B1) >>> 20) & MASK;
            return keys[slot] == rgb ? (vals[slot] & 0xFF) : -1;
        }

        void put(int rgb, byte index) {
            int slot = ((rgb * 0x9E3779B1) >>> 20) & MASK;
            keys[slot] = rgb;
            vals[slot] = index;
        }
    }

    private static BufferedImage mapToSharedPalette(BufferedImage argb, IndexColorModel palette, RgbIndexCache cache) {
        int w = argb.getWidth();
        int h = argb.getHeight();
        BufferedImage indexed = new BufferedImage(w, h, BufferedImage.TYPE_BYTE_INDEXED, palette);
        byte[] outPixels = ((java.awt.image.DataBufferByte) indexed.getRaster().getDataBuffer()).getData();
        int[] srcPixels = argb.getRGB(0, 0, w, h, null, 0, w);

        int paletteSize = palette.getMapSize();
        int[] pr = new int[paletteSize];
        int[] pg = new int[paletteSize];
        int[] pb = new int[paletteSize];
        for (int i = 1; i < paletteSize; i++) {
            pr[i] = palette.getRed(i);
            pg[i] = palette.getGreen(i);
            pb[i] = palette.getBlue(i);
        }

        for (int p = 0; p < srcPixels.length; p++) {
            int argbVal = srcPixels[p];
            if (((argbVal >>> 24) & 0xFF) < ALPHA_THRESHOLD) {
                outPixels[p] = 0;
                continue;
            }
            int rgb = argbVal & 0xFFFFFF;
            int cached = cache.get(rgb);
            if (cached >= 0) {
                outPixels[p] = (byte) cached;
                continue;
            }
            int r = (rgb >>> 16) & 0xFF;
            int g = (rgb >>> 8) & 0xFF;
            int b = rgb & 0xFF;
            int bestIdx = 1;
            int bestDist = Integer.MAX_VALUE;
            for (int i = 1; i < paletteSize; i++) {
                int dr = r - pr[i];
                int dg = g - pg[i];
                int db = b - pb[i];
                int dist = dr * dr + dg * dg + db * db;
                if (dist < bestDist) {
                    bestDist = dist;
                    bestIdx = i;
                    if (dist == 0) {
                        break;
                    }
                }
            }
            byte idxByte = (byte) bestIdx;
            cache.put(rgb, idxByte);
            outPixels[p] = idxByte;
        }
        return indexed;
    }

    /**
     * Deterministic median-cut color quantizer over all frames.
     * Index 0 is reserved for transparency; indices 1..255 hold the shared RGB palette.
     */
    private static IndexColorModel buildSharedGlobalPalette(List<BufferedImage> frames) {
        Map<Integer, Integer> histogram = new HashMap<>(2048);
        for (BufferedImage frame : frames) {
            int w = frame.getWidth();
            int h = frame.getHeight();
            int[] pixels = frame.getRGB(0, 0, w, h, null, 0, w);
            for (int argb : pixels) {
                if (((argb >>> 24) & 0xFF) < ALPHA_THRESHOLD) {
                    continue;
                }
                int rgb = argb & 0xFFFFFF;
                histogram.merge(rgb, 1, Integer::sum);
            }
        }

        byte[] r = new byte[256];
        byte[] g = new byte[256];
        byte[] b = new byte[256];
        // Index 0 = transparent placeholder
        r[0] = 0;
        g[0] = 0;
        b[0] = 0;

        if (histogram.isEmpty()) {
            return new IndexColorModel(8, 256, r, g, b, 0);
        }

        if (histogram.size() <= MAX_PALETTE_COLORS) {
            List<Integer> sortedColors = new ArrayList<>(histogram.keySet());
            Collections.sort(sortedColors);
            for (int i = 0; i < sortedColors.size(); i++) {
                int rgb = sortedColors.get(i);
                r[i + 1] = (byte) ((rgb >>> 16) & 0xFF);
                g[i + 1] = (byte) ((rgb >>> 8) & 0xFF);
                b[i + 1] = (byte) (rgb & 0xFF);
            }
            return new IndexColorModel(8, 256, r, g, b, 0);
        }

        // Median-cut splitting sorted by largest RGB channel span
        List<ColorBox> boxes = new ArrayList<>();
        boxes.add(new ColorBox(new ArrayList<>(histogram.entrySet())));

        while (boxes.size() < MAX_PALETTE_COLORS) {
            ColorBox best = null;
            int bestIdx = -1;
            int bestRange = 0;
            for (int i = 0; i < boxes.size(); i++) {
                ColorBox box = boxes.get(i);
                if (box.entries.size() > 1 && box.maxRange > bestRange) {
                    bestRange = box.maxRange;
                    best = box;
                    bestIdx = i;
                }
            }
            if (best == null) {
                break;
            }
            boxes.remove(bestIdx);
            ColorBox[] split = best.split();
            boxes.add(split[0]);
            boxes.add(split[1]);
        }

        for (int i = 0; i < boxes.size() && i < MAX_PALETTE_COLORS; i++) {
            int avg = boxes.get(i).averageRgb();
            r[i + 1] = (byte) ((avg >>> 16) & 0xFF);
            g[i + 1] = (byte) ((avg >>> 8) & 0xFF);
            b[i + 1] = (byte) (avg & 0xFF);
        }
        return new IndexColorModel(8, 256, r, g, b, 0);
    }

    private static final class ColorBox {
        final List<Map.Entry<Integer, Integer>> entries;
        final int splitChannel; // 0=R, 1=G, 2=B
        final int maxRange;

        ColorBox(List<Map.Entry<Integer, Integer>> entries) {
            this.entries = entries;
            int minR = 255, maxR = 0;
            int minG = 255, maxG = 0;
            int minB = 255, maxB = 0;
            for (Map.Entry<Integer, Integer> e : entries) {
                int rgb = e.getKey();
                int cr = (rgb >>> 16) & 0xFF;
                int cg = (rgb >>> 8) & 0xFF;
                int cb = rgb & 0xFF;
                if (cr < minR) minR = cr;
                if (cr > maxR) maxR = cr;
                if (cg < minG) minG = cg;
                if (cg > maxG) maxG = cg;
                if (cb < minB) minB = cb;
                if (cb > maxB) maxB = cb;
            }
            int rr = maxR - minR;
            int rg = maxG - minG;
            int rb = maxB - minB;
            if (rr >= rg && rr >= rb) {
                this.splitChannel = 0;
                this.maxRange = rr;
            } else if (rg >= rb) {
                this.splitChannel = 1;
                this.maxRange = rg;
            } else {
                this.splitChannel = 2;
                this.maxRange = rb;
            }
        }

        ColorBox[] split() {
            final int shift = (2 - splitChannel) * 8;
            entries.sort(Comparator.comparingInt(e -> (e.getKey() >>> shift) & 0xFF));
            int totalWeight = 0;
            for (Map.Entry<Integer, Integer> e : entries) {
                totalWeight += e.getValue();
            }
            int half = totalWeight / 2;
            int acc = 0;
            int splitIdx = 1;
            for (int i = 0; i < entries.size() - 1; i++) {
                acc += entries.get(i).getValue();
                if (acc >= half) {
                    splitIdx = i + 1;
                    break;
                }
            }
            return new ColorBox[] {
                    new ColorBox(new ArrayList<>(entries.subList(0, splitIdx))),
                    new ColorBox(new ArrayList<>(entries.subList(splitIdx, entries.size())))
            };
        }

        int averageRgb() {
            long sumR = 0, sumG = 0, sumB = 0, total = 0;
            for (Map.Entry<Integer, Integer> e : entries) {
                int rgb = e.getKey();
                int w = e.getValue();
                sumR += ((rgb >>> 16) & 0xFF) * (long) w;
                sumG += ((rgb >>> 8) & 0xFF) * (long) w;
                sumB += (rgb & 0xFF) * (long) w;
                total += w;
            }
            if (total == 0) {
                return 0;
            }
            int ar = (int) Math.round((double) sumR / total);
            int ag = (int) Math.round((double) sumG / total);
            int ab = (int) Math.round((double) sumB / total);
            return (ar << 16) | (ag << 8) | ab;
        }
    }

}
