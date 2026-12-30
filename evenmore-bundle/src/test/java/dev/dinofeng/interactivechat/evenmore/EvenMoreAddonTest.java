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
package dev.dinofeng.interactivechat.evenmore;

import com.loohp.interactivechat.libs.net.kyori.adventure.text.Component;
import com.loohp.interactivechat.libs.net.kyori.adventure.text.format.TextDecoration;
import com.loohp.interactivechatdiscordsrvaddon.hooks.itemsadder.ItemsAdderHook;
import com.loohp.interactivechatdiscordsrvaddon.hooks.nexo.NexoHook;
import com.loohp.interactivechatdiscordsrvaddon.utils.AnimatedTooltipGifRenderer;
import com.loohp.interactivechatdiscordsrvaddon.utils.AnimationDetector;
import com.loohp.interactivechatdiscordsrvaddon.utils.DiscordTextSanitizer;
import dev.dinofeng.interactivechat.evenmore.api.EvenMoreAddonAPI;
import dev.dinofeng.interactivechat.evenmore.api.crate.CrateInfo;
import dev.dinofeng.interactivechat.evenmore.api.crate.CrateOpenRecord;
import dev.dinofeng.interactivechat.evenmore.api.crate.CrateProvider;
import dev.dinofeng.interactivechat.evenmore.api.placeholder.ChatPlaceholderContext;
import dev.dinofeng.interactivechat.evenmore.api.placeholder.ChatPlaceholderProvider;
import dev.dinofeng.interactivechat.evenmore.api.placeholder.PlaceholderResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

public class EvenMoreAddonTest {

    @Test
    public void testStripMiniMessageAndTruncateTitle() {
        String raw = "<obfuscated><white>♦♦</white></obfuscated> "
                + "<bold><c:#FA8D13>ᴘ</c></bold><bold><c:#FA9320>ʀ</c></bold>"
                + "<bold><c:#F9992C>ɪ</c></bold><bold><c:#F99E39>ᴍ</c></bold>"
                + "<bold><c:#F9A445>ᴏ</c></bold><bold><c:#F9AA52>ʀ</c></bold>"
                + "<bold><c:#F8B05E>ᴅ</c></bold><bold><c:#F8B56B>ɪ</c></bold>"
                + "<bold><c:#F8BB77>ᴀ</c></bold><bold><c:#F8C184>ʟ</c></bold>"
                + "<bold><c:#F7C791> </c></bold><bold><c:#F7CD9D>ᴘ</c></bold>"
                + "<bold><c:#F7D2AA>ɪ</c></bold><bold><c:#F6D8B6>ᴄ</c></bold>"
                + "<bold><c:#F6DEC3>ᴋ</c></bold><bold><c:#F6E4CF>ᴀ</c></bold>"
                + "<bold><c:#F6E9DC>x</c></bold><bold><c:#F5EFE8>ᴇ</c></bold> "
                + "<obfuscated><white>♦♦";

        assertTrue(raw.length() > 256);
        String sanitized = DiscordTextSanitizer.sanitizeEmbedTitle(raw, true);
        assertEquals("♦♦ ᴘʀɪᴍᴏʀᴅɪᴀʟ ᴘɪᴄᴋᴀxᴇ ♦♦", sanitized);
        assertTrue(sanitized.length() <= 256);

        // Screenshot 1: bare hex gradient codes (#RRGGBB)
        String hexCrate = "#00F4FBv#17F0F6o#2EEBF1ᴛ#44E7ECᴇ #72DEE1ᴄ#89DADCʀ#9FD6D7ᴀ#B6D1D2ᴛ#CDCDCDᴇ";
        assertEquals("voᴛᴇ ᴄʀᴀᴛᴇ", DiscordTextSanitizer.stripUnparsedMiniMessageTags(hexCrate));

        // Screenshot 2: negated MiniMessage tags (<!italic>, </!obfuscated>, etc.)
        String negated = "<!italic><!underlined><!strikethrough><!obfuscated>ᴛ</!obfuscated></!strikethrough></!underlined></!italic>"
                + "<!italic><!obfuscated>ᴋ</!obfuscated></!italic>";
        assertEquals("ᴛᴋ", DiscordTextSanitizer.stripUnparsedMiniMessageTags(negated));

        // Same stripping inside CrateOpenEventBridge
        assertEquals("voᴛᴇ ᴄʀᴀᴛᴇ", dev.dinofeng.interactivechat.evenmore.core.crate.CrateOpenEventBridge.stripAllFormatting(hexCrate));
        assertEquals("ᴛᴋ", dev.dinofeng.interactivechat.evenmore.core.crate.CrateOpenEventBridge.stripAllFormatting(negated));
    }

    @Test
    public void testMiniMessageComponentNormalizerForTooltips() {
        String zangetsu = "<b><gradient:#FFFFFF:#CA9B9B:#9B5656:#7E2C2C:#5D1212:#420000>Zangetsu</gradient></b>";
        Component normalized = com.loohp.interactivechatdiscordsrvaddon.utils.MiniMessageComponentNormalizer.normalize(Component.text(zangetsu));
        String plain = com.loohp.interactivechat.libs.net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(normalized);
        assertEquals("Zangetsu", plain);

        // Also parses bare hex gradients outside tags without breaking <gradient:...>
        String bareHex = "#00F4FBv#17F0F6o#2EEBF1t#44E7ECe";
        Component normHex = com.loohp.interactivechatdiscordsrvaddon.utils.MiniMessageComponentNormalizer.normalize(Component.text(bareHex));
        String plainHex = com.loohp.interactivechat.libs.net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(normHex);
        assertEquals("vote", plainHex);
    }

    @Test
    public void testAnimationDetectorAndCustomApiPredicate() {
        EvenMoreAddonAPI api = new EvenMoreAddonAPI();
        EvenMoreAddonAPI.setInstance(api);
        try {
            assertFalse(AnimationDetector.hasAnimatedContent(Component.text("Static Item")));
            assertTrue(AnimationDetector.hasAnimatedContent(Component.text("Magic").decorate(TextDecoration.OBFUSCATED)));
            assertTrue(AnimationDetector.hasAnimatedContent(Component.text("§kabc")));

            api.registerAnimationPredicate((item, tips) -> true);
            assertTrue(AnimationDetector.hasAnimatedContent(Collections.emptyList(), null));
        } finally {
            EvenMoreAddonAPI.setInstance(null);
        }
    }

    @Test
    public void testEncodeAnimatedGif() throws Exception {
        BufferedImage f1 = new BufferedImage(32, 16, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g1 = f1.createGraphics();
        g1.setColor(Color.ORANGE);
        g1.fillRect(2, 2, 12, 12);
        g1.dispose();

        BufferedImage f2 = new BufferedImage(32, 16, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = f2.createGraphics();
        g2.setColor(Color.CYAN);
        g2.fillRect(16, 2, 12, 12);
        g2.dispose();

        byte[] gif = AnimatedTooltipGifRenderer.encodeGif(Arrays.asList(f1, f2), 80);
        assertNotNull(gif);
        assertEquals("GIF89a", new String(gif, 0, 6, StandardCharsets.US_ASCII));

        // Decode frames and verify static background/pixel color stays IDENTICAL across frames (no flickering)
        javax.imageio.ImageReader reader = javax.imageio.ImageIO.getImageReadersByFormatName("gif").next();
        try (javax.imageio.stream.ImageInputStream iis = javax.imageio.ImageIO.createImageInputStream(new java.io.ByteArrayInputStream(gif))) {
            reader.setInput(iis);
            assertEquals(2, reader.getNumImages(true));
            BufferedImage dec0 = reader.read(0);
            BufferedImage dec1 = reader.read(1);
            // Corner pixel (0,0) is transparent in both frames; orange/cyan remain stable
            assertEquals(0, (dec0.getRGB(0, 0) >>> 24) & 0xFF);
            assertEquals(0, (dec1.getRGB(0, 0) >>> 24) & 0xFF);
            assertEquals(Color.ORANGE.getRGB(), dec0.getRGB(4, 4));
            assertEquals(Color.CYAN.getRGB(), dec1.getRGB(18, 4));
        } finally {
            reader.dispose();
        }
    }

    @Test
    public void testNexoAndItemsAdderPackDiscovery(@TempDir Path tempDir) throws Exception {
        Path nexoDir = tempDir.resolve("Nexo");
        Files.createDirectories(nexoDir.resolve("pack/external_packs"));
        Files.write(nexoDir.resolve("pack/external_packs/ignored.zip"), new byte[] {1, 2});
        assertNull(NexoHook.findPackFileInDirectory(nexoDir.toFile()));

        Files.write(nexoDir.resolve("pack/pack.zip"), new byte[] {1, 2, 3, 4});
        File nexoFound = NexoHook.findPackFileInDirectory(nexoDir.toFile());
        assertNotNull(nexoFound);
        assertEquals("pack.zip", nexoFound.getName());

        Path iaDir = tempDir.resolve("ItemsAdder");
        Files.createDirectories(iaDir.resolve("output"));
        Files.write(iaDir.resolve("output/generated.zip"), new byte[] {1, 2, 3});
        File iaFound = ItemsAdderHook.findPackFileInDirectory(iaDir.toFile());
        assertNotNull(iaFound);
        assertEquals("generated.zip", iaFound.getName());
    }

    @Test
    public void testOpenApiRegistries() {
        EvenMoreAddonAPI api = new EvenMoreAddonAPI();

        ChatPlaceholderProvider low = new ChatPlaceholderProvider() {
            public String getId() { return "low"; }
            public Pattern getPattern() { return Pattern.compile("\\[low\\]"); }
            public int getPriority() { return 1; }
            public Optional<PlaceholderResult> resolve(ChatPlaceholderContext ctx) { return Optional.empty(); }
        };
        ChatPlaceholderProvider high = new ChatPlaceholderProvider() {
            public String getId() { return "high"; }
            public Pattern getPattern() { return Pattern.compile("\\[high\\]"); }
            public int getPriority() { return 10; }
            public Optional<PlaceholderResult> resolve(ChatPlaceholderContext ctx) { return Optional.empty(); }
        };

        api.registerPlaceholder(low);
        api.registerPlaceholder(high);
        assertEquals("high", api.getPlaceholderProviders().get(0).getId());
        assertTrue(api.unregisterPlaceholder("high"));
        assertEquals(1, api.getPlaceholderProviders().size());

        CrateProvider mockCrate = new CrateProvider() {
            public String getId() { return "mockcrates"; }
            public boolean isAvailable() { return true; }
            public List<String> getCrateIds() { return Collections.singletonList("vote"); }
            public Optional<CrateInfo> getCrate(String crateId) {
                return "vote".equals(crateId)
                        ? Optional.of(new CrateInfo("mockcrates", "vote", "Vote Crate", null, Collections.emptyList()))
                        : Optional.empty();
            }
        };
        api.registerCrateProvider(mockCrate);
        assertEquals(1, api.getAvailableCrateProviders().size());
        assertTrue(api.getAvailableCrateProviders().get(0).getCrate("vote").isPresent());
        assertTrue(api.unregisterCrateProvider("mockcrates"));
        assertTrue(api.getAvailableCrateProviders().isEmpty());

        final String[] captured = new String[1];
        api.registerCrateOpenListener(record -> captured[0] = record.getPlayerName() + ":" + record.getCrateName() + ":" + record.getRewardName());
        api.fireCrateOpen(new CrateOpenRecord("excellentcrates", java.util.UUID.randomUUID(), "Dino", "vote", "Vote Crate", "Diamond", 12.5, null));
        assertEquals("Dino:Vote Crate:Diamond", captured[0]);
    }

}
