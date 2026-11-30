package com.portfolio.studio.controller;

import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;

import com.portfolio.studio.model.BlogPost;
import com.portfolio.studio.model.GalleryEntry;
import com.portfolio.studio.model.IntroVariant;
import com.portfolio.studio.model.Project;
import com.portfolio.studio.service.MediaStorageService;
import com.portfolio.studio.service.PortfolioService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;


// All request mappings share the common parent path 
// `/cmsmgmnt`vscode-spring-boot(EXTRACT_REQUEST_MAPPING_PARENT_PATH)

// This script is made on spring boot framework version 3.x
// Since Spring Boot 3.x uses Jakarta EE 9+, 
// all imports are from `jakarta.*` packages instead of `javax.*`

// I have updated the version to 4.x, you dont have to care about the 
// field HttpStatus.PAYLOAD_TOO_LARGE is deprecated since version 7.0
// its not really that big of a deal for now, as it only affects the handling of large file uploads.

// Plus, why do i have to care about this deprecation warning right now?
// I only update because that damn CVE! 
// AND I AM USING THAT VERSION BECAUSE I ONLY HAVE THAT ON MY COMPUTER! 
// So yeah, I am not going to bother with that deprecation warning for now.

@Controller //NO NEED TO CHANGE THIS FOR NOW, 3.X PROBLEM 
public class StudioController {

    private final PortfolioService portfolioService;
    private final MediaStorageService mediaStorageService;

    public StudioController(PortfolioService portfolioService, MediaStorageService mediaStorageService) {
        this.portfolioService = portfolioService;
        this.mediaStorageService = mediaStorageService;
    }

    @GetMapping("/cmsmgmnt/sign-in")
    public String signIn(Authentication authentication, Model model, HttpSession session) {
        if (authentication != null && authentication.isAuthenticated() && !(authentication instanceof AnonymousAuthenticationToken)) {
            return "redirect:/cmsmgmnt/dashboard";
        }

        model.addAttribute("pageTitle", "Sign in");
        model.addAttribute("authError", session.getAttribute("studioAuthError"));
        session.removeAttribute("studioAuthError");
        return "studio/auth/login";
    }

    @GetMapping("/cmsmgmnt/dashboard")
    public String dashboard(Model model, Authentication authentication) {
        applyStudioShell(model, "dashboard", authentication);
        model.addAttribute("counts", portfolioService.loadDashboardCounts());
        model.addAttribute("draftProjects", portfolioService.listDraftProjects());
        model.addAttribute("draftGallery", portfolioService.listDraftGalleryEntries());
        model.addAttribute("draftPosts", portfolioService.listDraftBlogPosts());
        model.addAttribute("recentAudit", portfolioService.listRecentAuditEntries());
        model.addAttribute("introEnabled", portfolioService.isIntroEnabled());
        model.addAttribute("introVariant", portfolioService.getIntroVariant().getValue());
        return "studio/dashboard/index";
    }

    @PostMapping("/cmsmgmnt/dashboard/intro")
    public String updateIntro(
        @RequestParam(name = "enabled", defaultValue = "false") boolean enabled,
        @RequestParam(name = "variant") IntroVariant variant,
        Authentication authentication,
        HttpServletRequest request,
        RedirectAttributes redirectAttributes
    ) {
        portfolioService.setIntroSettings(enabled, variant, authentication.getName(), request.getRemoteAddr());
        flashSaved(redirectAttributes, "Homepage intro settings saved.");
        return "redirect:/cmsmgmnt/dashboard";
    }

    @GetMapping("/cmsmgmnt/projects")
    public String projects(Model model, Authentication authentication) {
        applyStudioShell(model, "projects", authentication);
        model.addAttribute("projects", portfolioService.listAllProjects());
        return "studio/projects/list";
    }

    @GetMapping("/cmsmgmnt/projects/new")
    public String newProject(Model model, Authentication authentication) {
        applyStudioShell(model, "projects", authentication);
        model.addAttribute("project", new Project());
        return "studio/projects/form";
    }

    @GetMapping("/cmsmgmnt/projects/{id}/edit")
    public String editProject(@PathVariable long id, Model model, Authentication authentication, RedirectAttributes redirectAttributes) {
        return portfolioService.findProjectById(id)
            .map(project -> {
                applyStudioShell(model, "projects", authentication);
                model.addAttribute("project", project);
                return "studio/projects/form";
            })
            .orElseGet(() -> {
                flashError(redirectAttributes, "Project not found.");
                return "redirect:/cmsmgmnt/projects";
            });
    }

    @PostMapping("/cmsmgmnt/projects/save")
    public String saveProject(
        @Valid @ModelAttribute("project") Project project,
        BindingResult bindingResult,
        @RequestParam(name = "cardImageFile", required = false) MultipartFile cardImageFile,
        @RequestParam(name = "galleryFiles", required = false) MultipartFile[] galleryFiles,
        Model model,
        Authentication authentication,
        RedirectAttributes redirectAttributes
    ) {
        if (bindingResult.hasErrors()) {
            applyStudioShell(model, "projects", authentication);
            model.addAttribute("formError", "Please complete the required fields.");
            return "studio/projects/form";
        }

        try {
            portfolioService.saveProject(project, cardImageFile, galleryFiles);
            flashSaved(redirectAttributes, "Project saved.");
            return "redirect:/cmsmgmnt/projects";
        } catch (RuntimeException exception) {
            applyStudioShell(model, "projects", authentication);
            model.addAttribute("formError", exception.getMessage());
            return "studio/projects/form";
        }
    }

    @PostMapping("/cmsmgmnt/projects/{id}/delete")
    public String deleteProject(@PathVariable long id, RedirectAttributes redirectAttributes) {
        portfolioService.deleteProject(id);
        flashDeleted(redirectAttributes, "Project deleted.");
        return "redirect:/cmsmgmnt/projects";
    }

    @GetMapping("/cmsmgmnt/gallery")
    public String galleryEntries(Model model, Authentication authentication) {
        applyStudioShell(model, "gallery", authentication);
        model.addAttribute("entries", portfolioService.listAllGalleryEntries());
        return "studio/gallery/list";
    }

    @GetMapping("/cmsmgmnt/gallery/new")
    public String newGalleryEntry(Model model, Authentication authentication) {
        applyStudioShell(model, "gallery", authentication);
        model.addAttribute("entry", new GalleryEntry());
        return "studio/gallery/form";
    }

    @GetMapping("/cmsmgmnt/gallery/{id}/edit")
    public String editGalleryEntry(@PathVariable long id, Model model, Authentication authentication, RedirectAttributes redirectAttributes) {
        return portfolioService.findGalleryEntryById(id)
            .map(entry -> {
                applyStudioShell(model, "gallery", authentication);
                model.addAttribute("entry", entry);
                return "studio/gallery/form";
            })
            .orElseGet(() -> {
                flashError(redirectAttributes, "Gallery entry not found.");
                return "redirect:/cmsmgmnt/gallery";
            });
    }

    @PostMapping("/cmsmgmnt/gallery/save")
    public String saveGalleryEntry(
        @Valid @ModelAttribute("entry") GalleryEntry entry,
        BindingResult bindingResult,
        @RequestParam(name = "mediaFiles", required = false) MultipartFile[] mediaFiles,
        Model model,
        Authentication authentication,
        RedirectAttributes redirectAttributes
    ) {
        if (bindingResult.hasErrors()) {
            applyStudioShell(model, "gallery", authentication);
            model.addAttribute("formError", "Please complete the required fields.");
            return "studio/gallery/form";
        }

        try {
            portfolioService.saveGalleryEntry(entry, mediaFiles);
            flashSaved(redirectAttributes, "Gallery entry saved.");
            return "redirect:/cmsmgmnt/gallery";
        } catch (RuntimeException exception) {
            applyStudioShell(model, "gallery", authentication);
            model.addAttribute("formError", exception.getMessage());
            return "studio/gallery/form";
        }
    }

    @PostMapping("/cmsmgmnt/gallery/{id}/delete")
    public String deleteGalleryEntry(@PathVariable long id, RedirectAttributes redirectAttributes) {
        portfolioService.deleteGalleryEntry(id);
        flashDeleted(redirectAttributes, "Gallery entry deleted.");
        return "redirect:/cmsmgmnt/gallery";
    }

    @GetMapping("/cmsmgmnt/blog")
    public String blogPosts(Model model, Authentication authentication) {
        applyStudioShell(model, "blog", authentication);
        model.addAttribute("posts", portfolioService.listAllBlogPosts());
        return "studio/blog/list";
    }

    @GetMapping("/cmsmgmnt/blog/new")
    public String newBlogPost(Model model, Authentication authentication) {
        applyStudioShell(model, "blog", authentication);
        model.addAttribute("post", new BlogPost());
        return "studio/blog/form";
    }

    @GetMapping("/cmsmgmnt/blog/{id}/edit")
    public String editBlogPost(@PathVariable long id, Model model, Authentication authentication, RedirectAttributes redirectAttributes) {
        return portfolioService.findBlogPostById(id)
            .map(post -> {
                applyStudioShell(model, "blog", authentication);
                model.addAttribute("post", post);
                return "studio/blog/form";
            })
            .orElseGet(() -> {
                flashError(redirectAttributes, "Blog post not found.");
                return "redirect:/cmsmgmnt/blog";
            });
    }

    @PostMapping("/cmsmgmnt/blog/save")
    public String saveBlogPost(
        @Valid @ModelAttribute("post") BlogPost post,
        BindingResult bindingResult,
        @RequestParam(name = "coverImageFile", required = false) MultipartFile coverImageFile,
        Model model,
        Authentication authentication,
        RedirectAttributes redirectAttributes
    ) {
        if (bindingResult.hasErrors()) {
            applyStudioShell(model, "blog", authentication);
            model.addAttribute("formError", "Please complete the required fields.");
            return "studio/blog/form";
        }

        try {
            portfolioService.saveBlogPost(post, coverImageFile);
            flashSaved(redirectAttributes, "Blog post saved.");
            return "redirect:/cmsmgmnt/blog";
        } catch (RuntimeException exception) {
            applyStudioShell(model, "blog", authentication);
            model.addAttribute("formError", exception.getMessage());
            return "studio/blog/form";
        }
    }

    @PostMapping("/cmsmgmnt/blog/{id}/delete")
    public String deleteBlogPost(@PathVariable long id, RedirectAttributes redirectAttributes) {
        portfolioService.deleteBlogPost(id);
        flashDeleted(redirectAttributes, "Blog post deleted.");
        return "redirect:/cmsmgmnt/blog";
    }

    @PostMapping("/cmsmgmnt/media/upload")
    public ResponseEntity<Map<String, String>> uploadInlineImage(@RequestParam("file") MultipartFile file) {
        try {
            MediaStorageService.StoredFile stored = mediaStorageService.store(file, "blog");
            return ResponseEntity.ok(Map.of("url", stored.publicPath()));
        } catch (IllegalArgumentException | IllegalStateException exception) {
            return ResponseEntity.badRequest().body(Map.of("error", exception.getMessage()));
        }
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, String>> handleMaxUpload(MaxUploadSizeExceededException exception) {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE) //NO NEED TO CHANGE THIS FOR NOW, 3.X PROBLEM
            .body(Map.of("error", "Image is too large to upload."));
    }

    @GetMapping("/cmsmgmnt/media")
    public String mediaLibrary(Model model, Authentication authentication) {
        applyStudioShell(model, "media", authentication);
        model.addAttribute("mediaItems", portfolioService.listMediaLibrary());
        return "studio/media/index";
    }

    private void applyStudioShell(Model model, String activeNav, Authentication authentication) {
        String place = switch (activeNav) {
            case "dashboard" -> "Dashboard";
            case "projects" -> "Projects";
            case "gallery" -> "Gallery";
            case "blog" -> "Blog";
            case "media" -> "Media";
            default -> "Desk";
        };
        model.addAttribute("pageTitle", place);
        model.addAttribute("activeNav", activeNav);
        model.addAttribute("cmsPlace", place);
        model.addAttribute("cmsLocation", "You are now at: " + place);
        model.addAttribute("studioUsername", authentication == null ? "" : authentication.getName());
    }

    private void flashSaved(RedirectAttributes redirectAttributes, String message) {
        flash(redirectAttributes, "saved", message);
    }

    private void flashDeleted(RedirectAttributes redirectAttributes, String message) {
        flash(redirectAttributes, "deleted", message);
    }

    private void flashError(RedirectAttributes redirectAttributes, String message) {
        flash(redirectAttributes, "error", message);
    }

    private void flash(RedirectAttributes redirectAttributes, String kind, String message) {
        redirectAttributes.addFlashAttribute("flashMessage", message);
        redirectAttributes.addFlashAttribute("flashKind", kind);
    }
}

// reserved for potential future portfolio-related methods
// may be S3 integration for media storage in the future