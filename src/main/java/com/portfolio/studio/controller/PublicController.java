package com.portfolio.studio.controller;

import java.util.List;

import com.portfolio.studio.model.GalleryEntry;
import com.portfolio.studio.service.PortfolioService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tools.jackson.databind.ObjectMapper;

@Controller
public class PublicController {

    private final PortfolioService portfolioService;
    private final ObjectMapper objectMapper;

    public PublicController(PortfolioService portfolioService, ObjectMapper objectMapper) {
        this.portfolioService = portfolioService;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("pageTitle", "Portfolio");
        boolean introEnabled = portfolioService.isIntroEnabled();
        model.addAttribute("introEnabled", introEnabled);
        model.addAttribute("introVariant", portfolioService.getIntroVariant().getValue());
        model.addAttribute("headerSettled", !introEnabled);
        model.addAttribute("workProjectsJson", objectMapper.writeValueAsString(portfolioService.buildWorkProjectsMap()));
        model.addAttribute("galleryEntries", portfolioService.listPublishedGalleryEntries());
        model.addAttribute("blogPosts", portfolioService.listPublishedBlogPosts());
        return "public/index";
    }

    @GetMapping("/gallery")
    public String gallery(Model model) {
        List<GalleryEntry> entries = portfolioService.listPublishedGalleryEntries();
        model.addAttribute("pageTitle", "Gallery");
        model.addAttribute("galleryEntries", entries);
        portfolioService.pickRandomGalleryPicture(entries).ifPresent(picture -> {
            for (GalleryEntry entry : entries) {
                if (entry.getId() == picture.getGalleryEntryId()) {
                    model.addAttribute("featuredEntry", entry);
                    model.addAttribute("featuredMedia", picture);
                    return;
                }
            }
        });
        if (!model.containsAttribute("featuredEntry")) {
            portfolioService.pickRandomGalleryEntry(entries)
                .ifPresent(entry -> model.addAttribute("featuredEntry", entry));
        }
        return "public/gallery";
    }

    @GetMapping("/gallery/{id}")
    public String galleryDetail(@PathVariable long id, Model model) {
        return portfolioService.findPublishedGalleryEntryById(id)
            .map(entry -> {
                model.addAttribute("pageTitle", entry.getTitle());
                model.addAttribute("entry", entry);
                return "public/gallery-detail";
            })
            .orElse("redirect:/gallery");
    }

    @GetMapping("/work/{id}")
    public String workDetail(@PathVariable long id, Model model) {
        return portfolioService.findPublishedProjectById(id)
            .map(project -> {
                model.addAttribute("pageTitle", project.getTitle());
                model.addAttribute("project", project);
                return "public/work-detail";
            })
            .orElse("redirect:/");
    }

    @GetMapping("/blog")
    public String blog(Model model) {
        model.addAttribute("pageTitle", "Blog");
        model.addAttribute("blogPosts", portfolioService.listPublishedBlogPosts());
        return "public/blog";
    }

    @GetMapping("/blog/{id}")
    public String blogDetail(@PathVariable long id, Model model) {
        return portfolioService.findPublishedBlogPostById(id)
            .map(post -> {
                model.addAttribute("pageTitle", post.getTitle());
                model.addAttribute("post", post);
                return "public/blog-detail";
            })
            .orElse("redirect:/blog");
    }
}
