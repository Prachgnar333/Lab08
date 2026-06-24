package com.cloudstorage.controller;

import com.cloudstorage.exception.QuotaExceededException;
import com.cloudstorage.model.File;
import com.cloudstorage.model.User;
import com.cloudstorage.service.StorageService;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.security.Principal;
import java.util.List;
import java.util.Optional;

@Controller
public class AuthController {

    private final StorageService storageService;

    public AuthController(StorageService storageService) {
        this.storageService = storageService;
    }

    @GetMapping("/")
    public String index() {
        return "redirect:/dashboard";
    }

    @GetMapping("/login")
    public String loginPage() {
        return "login";
    }

    @GetMapping("/register")
    public String registerPage() {
        return "register";
    }

    @PostMapping("/register")
    public String registerUser(@RequestParam String username, @RequestParam String password, Model model) {
        try {
            storageService.registerUser(username, password);
            return "redirect:/login?registered=true";
        } catch (Exception e) {
            model.addAttribute("error", e.getMessage());
            return "register";
        }
    }

    @GetMapping("/dashboard")
    public String dashboard(Principal principal, Model model) {
        if (principal == null) {
            return "redirect:/login";
        }
        
        Optional<User> userOpt = storageService.findUserByUsername(principal.getName());
        if (userOpt.isEmpty()) {
            return "redirect:/login?logout";
        }

        User user = userOpt.get();
        List<File> files = storageService.getAllFilesForUser(user);
        long usedBytes = storageService.getTotalStorageUsedByUser(user);
        long quotaBytes = storageService.getQuotaLimitBytes();

        double usedMb = (double) usedBytes / (1024 * 1024);
        double quotaMb = (double) quotaBytes / (1024 * 1024);
        double percentUsed = ((double) usedBytes / quotaBytes) * 100;

        model.addAttribute("username", user.getUsername());
        model.addAttribute("files", files);
        model.addAttribute("usedBytes", usedBytes);
        model.addAttribute("quotaBytes", quotaBytes);
        model.addAttribute("usedMb", String.format("%.2f", usedMb));
        model.addAttribute("quotaMb", String.format("%.2f", quotaMb));
        model.addAttribute("percentUsed", Math.min(100.0, percentUsed));

        return "dashboard";
    }

    @PostMapping("/upload")
    public String uploadFile(@RequestParam("file") MultipartFile file, Principal principal, RedirectAttributes redirectAttributes) {
        if (principal == null) {
            return "redirect:/login";
        }

        if (file.isEmpty()) {
            redirectAttributes.addFlashAttribute("error", "Please select a valid file to upload.");
            return "redirect:/dashboard";
        }

        Optional<User> userOpt = storageService.findUserByUsername(principal.getName());
        if (userOpt.isEmpty()) {
            return "redirect:/login";
        }

        try {
            storageService.uploadFile(file, userOpt.get());
            redirectAttributes.addFlashAttribute("success", "File '" + file.getOriginalFilename() + "' uploaded successfully!");
        } catch (QuotaExceededException qee) {
            redirectAttributes.addFlashAttribute("error", qee.getMessage());
        } catch (IOException e) {
            redirectAttributes.addFlashAttribute("error", "Error uploading file: " + e.getMessage());
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }

        return "redirect:/dashboard";
    }

    @GetMapping("/download/{id}")
    @ResponseBody
    public ResponseEntity<Resource> downloadFile(@PathVariable Long id, Principal principal) {
        if (principal == null) {
            return ResponseEntity.status(403).build();
        }

        Optional<User> userOpt = storageService.findUserByUsername(principal.getName());
        if (userOpt.isEmpty()) {
            return ResponseEntity.status(403).build();
        }

        Optional<File> fileOpt = storageService.getFileById(id, userOpt.get());
        if (fileOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        File file = fileOpt.get();
        ByteArrayResource resource = new ByteArrayResource(file.getFileData());

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.getContentType() != null ? file.getContentType() : "application/octet-stream"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + file.getFilename() + "\"")
                .body(resource);
    }

    @PostMapping("/delete/{id}")
    public String deleteFile(@PathVariable Long id, Principal principal, RedirectAttributes redirectAttributes) {
        if (principal == null) {
            return "redirect:/login";
        }

        Optional<User> userOpt = storageService.findUserByUsername(principal.getName());
        if (userOpt.isEmpty()) {
            return "redirect:/login";
        }

        try {
            storageService.deleteFile(id, userOpt.get());
            redirectAttributes.addFlashAttribute("success", "File deleted successfully!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "Error deleting file: " + e.getMessage());
        }

        return "redirect:/dashboard";
    }
}
