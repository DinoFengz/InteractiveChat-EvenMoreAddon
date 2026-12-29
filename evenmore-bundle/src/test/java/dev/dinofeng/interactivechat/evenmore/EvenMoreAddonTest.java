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
    public void testEncodeAnimatedGif() {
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
