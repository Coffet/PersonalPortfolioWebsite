package com.portfolio.studio;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.Base64;
import java.util.Comparator;

import com.portfolio.studio.model.GalleryEntry;
import com.portfolio.studio.service.PortfolioService;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MultipartFile;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.containsString;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
class PublicGalleryPageTests {

    private static final Path TEST_ROOT = createTempDirectory();
    private static final Path TEST_DB = TEST_ROOT.resolve("portfolio-gallery-page-test.db");
    private static final Path TEST_UPLOADS = TEST_ROOT.resolve("uploads");
    private static final byte[] PIXEL_PNG = Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg=="
    );

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PortfolioService portfolioService;

    @LocalServerPort
    private int port;

    @DynamicPropertySource
    static void overrideProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:sqlite:" + TEST_DB.toString().replace("\\", "/"));
        registry.add("portfolio.storage.upload-root", () -> TEST_UPLOADS.toString().replace("\\", "/"));
        registry.add("portfolio.seed.enabled", () -> "false");
    }

    @AfterAll
    static void cleanup() throws IOException {
        if (Files.notExists(TEST_ROOT)) {
            return;
        }

        try (var walk = Files.walk(TEST_ROOT)) {
            walk.sorted(Comparator.reverseOrder())
                .forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException ignored) {
                        // Temporary test artifacts should not fail the suite cleanup.
                    }
                });
        }
    }

    @Test
    void homeLoaderAndStylesAreAvailable() throws Exception {
        mockMvc.perform(get("/assets/js/site-loader.js"))
            .andExpect(status().isOk());
        mockMvc.perform(get("/assets/images/potato-chip.gif"))
            .andExpect(status().isOk())
            .andExpect(header().string("Content-Type", containsString("image/gif")));
        mockMvc.perform(get("/assets/images/potato-chip-static.png"))
            .andExpect(status().isOk())
            .andExpect(header().string("Content-Type", containsString("image/png")));
        assertThat(mockMvc.perform(get("/assets/js/site-loader.js"))
            .andReturn().getResponse().getContentAsString())
            .contains("assets/images/potato-chip.gif")
            .contains("assets/images/potato-chip-static.png")
            .doesNotContain("media1.tenor.com");
        assertThat(mockMvc.perform(get("/assets/js/script.js"))
            .andReturn().getResponse().getContentAsString())
            .contains("prefers-reduced-motion")
            .contains("portfolioLoader?.leave()");
        mockMvc.perform(get("/"))
            .andExpect(header().string("Content-Security-Policy", containsString("https://media1.tenor.com")));
        assertThat(getPage(HttpClient.newHttpClient(), "/"))
            .contains("id=\"site-loader\"")
            .contains("/assets/js/site-loader.js?v=7")
            .contains("/assets/js/script.js?v=16")
            .contains("href=\"/assets/css/style.css?v=31\"")
            .contains("width: 80px; height: 80px;")
            .doesNotContain("site-loader__chip")
            .doesNotContain("onload=\"", "onerror=\"");
    }

    @Test
    void introMigrationPreservesExistingSiteSettings() throws Exception {
        String databaseUrl = "jdbc:sqlite:" + TEST_ROOT.resolve("existing-settings.db").toString().replace("\\", "/");
        Flyway.configure().dataSource(databaseUrl, null, null).mixed(true).target("3").load().migrate();
        try (var connection = DriverManager.getConnection(databaseUrl);
             var statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO site_settings (setting_key, setting_value) VALUES ('intro_variant', 'original')");
        }

        Flyway.configure().dataSource(databaseUrl, null, null).mixed(true).load().migrate();
        try (var connection = DriverManager.getConnection(databaseUrl);
             var statement = connection.createStatement();
             var result = statement.executeQuery(
                 "SELECT setting_key, setting_value FROM site_settings ORDER BY setting_key")) {
            assertThat(result.next()).isTrue();
            assertThat(result.getString("setting_key")).isEqualTo("intro_enabled");
            assertThat(result.getString("setting_value")).isEqualTo("1");
            assertThat(result.next()).isTrue();
            assertThat(result.getString("setting_key")).isEqualTo("intro_variant");
            assertThat(result.getString("setting_value")).isEqualTo("original");
            assertThat(result.next()).isFalse();
        }
    }

    @Test
    @WithMockUser(username = "owner", roles = "OWNER")
    void ownerCanDisableAndReenableHomepageIntro() throws Exception {
        assertThat(portfolioService.isIntroEnabled()).isTrue();
        mockMvc.perform(get("/cmsmgmnt/dashboard"))
            .andExpect(model().attribute("introEnabled", true));
        mockMvc.perform(post("/cmsmgmnt/dashboard/intro").param("variant", "CHIPS").with(csrf()))
            .andExpect(redirectedUrl("/cmsmgmnt/dashboard"));

        assertThat(portfolioService.isIntroEnabled()).isFalse();
        assertThat(getPage(HttpClient.newHttpClient(), "/"))
            .contains("data-intro-enabled=\"false\"", "has-settled-header intro-fallback")
            .doesNotContain("id=\"site-loader\"", "/assets/js/site-loader.js");
        mockMvc.perform(get("/cmsmgmnt/dashboard"))
            .andExpect(model().attribute("introEnabled", false));

        mockMvc.perform(post("/cmsmgmnt/dashboard/intro").param("enabled", "true").param("variant", "CHIPS").with(csrf()))
            .andExpect(redirectedUrl("/cmsmgmnt/dashboard"));
        assertThat(portfolioService.isIntroEnabled()).isTrue();
        assertThat(getPage(HttpClient.newHttpClient(), "/"))
            .contains("data-intro-enabled=\"true\"", "id=\"site-loader\"");
    }

    @Test
    @WithMockUser(username = "owner", roles = "OWNER")
    void ownerCanSwitchBetweenOriginalAndChipIntros() throws Exception {
        mockMvc.perform(post("/cmsmgmnt/dashboard/intro")
                .param("enabled", "true").param("variant", "ORIGINAL").with(csrf()))
            .andExpect(redirectedUrl("/cmsmgmnt/dashboard"));
        mockMvc.perform(get("/cmsmgmnt/dashboard"))
            .andExpect(model().attribute("introVariant", "original"));
        assertThat(getPage(HttpClient.newHttpClient(), "/"))
            .contains("data-intro-enabled=\"true\"", "data-intro-variant=\"original\"", "class=\"color-panel c1\"")
            .doesNotContain("id=\"site-loader\"", "/assets/js/site-loader.js");

        mockMvc.perform(post("/cmsmgmnt/dashboard/intro")
                .param("enabled", "true").param("variant", "CHIPS").with(csrf()))
            .andExpect(redirectedUrl("/cmsmgmnt/dashboard"));
        assertThat(getPage(HttpClient.newHttpClient(), "/"))
            .contains("data-intro-variant=\"chips\"", "id=\"site-loader\"");
    }

    @Test
    @WithMockUser(roles = "OWNER")
    void changingHomepageIntroRequiresCsrfAndValidInput() throws Exception {
        mockMvc.perform(post("/cmsmgmnt/dashboard/intro").param("enabled", "true"))
            .andExpect(status().isForbidden());
        mockMvc.perform(post("/cmsmgmnt/dashboard/intro").param("enabled", "invalid").param("variant", "CHIPS").with(csrf()))
            .andExpect(status().isBadRequest());
        mockMvc.perform(post("/cmsmgmnt/dashboard/intro").param("variant", "invalid").with(csrf()))
            .andExpect(status().isBadRequest());
    }

    @Test
    void anonymousVisitorCannotChangeHomepageIntro() throws Exception {
        mockMvc.perform(post("/cmsmgmnt/dashboard/intro").with(csrf()))
            .andExpect(status().is3xxRedirection());
    }

    @Test
    void galleryIndexUsesFeaturedCardAndGridWithoutFilterTabs() throws Exception {
        savePublished("North Dashboard", "UI", "visualization interface with calm hierarchy");
        savePublished("Flow State", "Motion", "Motion exploration");

        mockMvc.perform(get("/gallery"))
            .andExpect(status().isOk())
            .andExpect(view().name("public/gallery"))
            .andExpect(forwardedUrl("/WEB-INF/jsp/public/gallery.jsp"))
            .andExpect(model().attributeExists("featuredEntry"))
            .andExpect(model().attribute("galleryEntries", hasSize(2)))
            .andExpect(model().attributeDoesNotExist("showGalleryFilters", "galleryCategories"));
    }

    @Test
    void publicGalleryEscapesEntryContentBeforeRendering() throws Exception {
        GalleryEntry entry = new GalleryEntry();
        entry.setTitle("<em>Gallery title</em>");
        entry.setCategory("<strong>Gallery tag");
        entry.setIntroText("<i>Gallery intro</i>");
        entry.setBody("<b>Gallery notes</b>");
        entry.setPublished(true);
        long entryId = portfolioService.saveGalleryEntry(entry, null);

        HttpClient client = HttpClient.newHttpClient();
        String detailHtml = getPage(client, "/gallery/" + entryId);
        String indexHtml = getPage(client, "/gallery");

        assertThat(detailHtml)
            .contains("&lt;em&gt;Gallery title&lt;/em&gt;")
            .contains("&lt;strong&gt;Gallery tag")
            .contains("&lt;i&gt;Gallery intro&lt;/i&gt;")
            .contains("&lt;b&gt;Gallery notes&lt;/b&gt;")
            .doesNotContain("<em>Gallery title</em>")
            .doesNotContain("<b>Gallery notes</b>");
        assertThat(indexHtml)
            .contains("&lt;em&gt;Gallery title&lt;/em&gt;")
            .contains("&lt;i&gt;Gallery intro&lt;/i&gt;")
            .doesNotContain("<em>Gallery title</em>");
    }

    private String getPage(HttpClient client, String path) throws Exception {
        HttpResponse<String> response = client.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
            HttpResponse.BodyHandlers.ofString()
        );
        assertThat(response.statusCode()).isEqualTo(200);
        return response.body();
    }

    private void savePublished(String title, String category, String intro) {
        GalleryEntry entry = new GalleryEntry();
        entry.setTitle(title);
        entry.setCategory(category);
        entry.setIntroText(intro);
        entry.setPublished(true);
        entry.setSortOrder(1);
        MockMultipartFile image = new MockMultipartFile(
            "mediaFiles",
            title.toLowerCase().replace(' ', '-') + ".png",
            "image/png",
            PIXEL_PNG
        );
        portfolioService.saveGalleryEntry(entry, new MultipartFile[]{image});
    }

    private static Path createTempDirectory() {
        try {
            return Files.createTempDirectory("portfolio-gallery-page-test-");
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to create temporary test directory.", exception);
        }
    }
}
