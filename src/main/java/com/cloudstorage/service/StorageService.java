package com.cloudstorage.service;

import com.cloudstorage.exception.QuotaExceededException;
import com.cloudstorage.model.File;
import com.cloudstorage.model.User;
import com.cloudstorage.repository.FileRepository;
import com.cloudstorage.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class StorageService implements UserDetailsService {

    private final UserRepository userRepository;
    private final FileRepository fileRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${cloudstorage.quota.limit-bytes:5242880}") // Default 5 MB
    private long quotaLimitBytes;

    public StorageService(UserRepository userRepository, FileRepository fileRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.fileRepository = fileRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // --- User-related operations ---

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));
        return org.springframework.security.core.userdetails.User.withUsername(user.getUsername())
                .password(user.getPassword())
                .roles("USER")
                .build();
    }

    public User registerUser(String username, String password) {
        if (userRepository.findByUsername(username).isPresent()) {
            throw new IllegalArgumentException("Username already exists!");
        }
        String encodedPassword = passwordEncoder.encode(password);
        User user = new User(username, encodedPassword);
        return userRepository.save(user);
    }

    public Optional<User> findUserByUsername(String username) {
        return userRepository.findByUsername(username);
    }

    // --- File-related operations ---

    public List<File> getAllFilesForUser(User user) {
        return fileRepository.findByUser(user);
    }

    @Transactional
    public File uploadFile(MultipartFile multipartFile, User user) throws IOException {
        String filename = multipartFile.getOriginalFilename();
        if (filename == null || filename.isEmpty()) {
            throw new IllegalArgumentException("Invalid filename");
        }

        // Check if file with same name already exists for the user
        Optional<File> existingFileOpt = fileRepository.findByFilenameAndUser(filename, user);
        long sizeDifference = multipartFile.getSize();
        if (existingFileOpt.isPresent()) {
            // If replacing, the change in storage size is: new size - old size
            sizeDifference -= existingFileOpt.get().getFileSize();
        }

        long currentUsedStorage = getTotalStorageUsedByUser(user);
        if (currentUsedStorage + sizeDifference > quotaLimitBytes) {
            throw new QuotaExceededException("Storage quota exceeded! Uploading this file would exceed your limit of " 
                    + (quotaLimitBytes / 1024 / 1024) + " MB.");
        }

        File file;
        if (existingFileOpt.isPresent()) {
            file = existingFileOpt.get();
            file.setContentType(multipartFile.getContentType());
            file.setFileSize(multipartFile.getSize());
            file.setFileData(multipartFile.getBytes());
        } else {
            file = new File(
                filename,
                multipartFile.getContentType(),
                multipartFile.getSize(),
                multipartFile.getBytes(),
                user
            );
        }

        return fileRepository.save(file);
    }

    public Optional<File> getFileById(Long fileId, User user) {
        return fileRepository.findById(fileId)
                .filter(file -> file.getUser().getId().equals(user.getId()));
    }

    @Transactional
    public void deleteFile(Long fileId, User user) {
        File file = fileRepository.findById(fileId)
                .filter(f -> f.getUser().getId().equals(user.getId()))
                .orElseThrow(() -> new IllegalArgumentException("File not found or unauthorized"));
        fileRepository.delete(file);
    }

    public long getTotalStorageUsedByUser(User user) {
        return fileRepository.findByUser(user).stream()
                .mapToLong(File::getFileSize)
                .sum();
    }

    public long getQuotaLimitBytes() {
        return quotaLimitBytes;
    }
    
    public void setQuotaLimitBytes(long quotaLimitBytes) {
        this.quotaLimitBytes = quotaLimitBytes;
    }
}
