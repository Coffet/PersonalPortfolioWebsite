package com.portfolio.studio;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Comparator;

import com.portfolio.studio.model.GalleryEntry;
import com.portfolio.studio.service.PortfolioService;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MultipartFile;

import static org.hamcrest.Matchers.hasSize;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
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
