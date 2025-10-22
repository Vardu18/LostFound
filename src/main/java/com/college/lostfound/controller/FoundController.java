package com.college.lostfound.controller;

import com.college.lostfound.dto.FoundItemWithUserDto;
import com.college.lostfound.model.FoundItem;
import com.college.lostfound.model.User;
import com.college.lostfound.repository.FoundItemRepository;
import com.college.lostfound.repository.UserRepository;
import com.college.lostfound.service.ItemService;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/found")
public class FoundController {
    private final ItemService itemService;
    private final UserRepository userRepository;
    private final FoundItemRepository foundItemRepository;

    public FoundController(ItemService itemService, UserRepository userRepository, FoundItemRepository foundItemRepository) {
        this.itemService = itemService;
        this.userRepository = userRepository;
        this.foundItemRepository = foundItemRepository;
    }

    @PostMapping
    public ResponseEntity<?> create(@AuthenticationPrincipal UserDetails principal, @RequestBody FoundRequest req) {
        User user = userRepository.findByEmail(principal.getUsername()).orElseThrow();
        FoundItem item = itemService.addFoundItem(user.getId(), req.itemType(), req.category(), req.location(), req.dateFound(), req.photoUrl());
        return ResponseEntity.ok(Map.of("message", "Found item added successfully", "id", item.getId()));
    }

    @GetMapping
    public List<FoundItem> listAll() { return itemService.getAllFound(); }

    @GetMapping("/with-users")
    public List<FoundItemWithUserDto> listAllWithUsers() {
        return foundItemRepository.findAllWithUser().stream()
                .map(FoundItemWithUserDto::from)
                .collect(Collectors.toList());
    }

    @GetMapping("/{id}/details")
    public ResponseEntity<FoundItemWithUserDto> getItemDetails(@PathVariable Long id) {
        return foundItemRepository.findByIdWithUser(id)
                .map(item -> ResponseEntity.ok(FoundItemWithUserDto.from(item)))
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/user/{id}")
    public List<FoundItem> listByUser(@PathVariable Long id) { return itemService.getFoundByUser(id); }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id, @AuthenticationPrincipal UserDetails principal) {
        User user = userRepository.findByEmail(principal.getUsername()).orElseThrow();
        itemService.deleteFound(id, user.getId());
        return ResponseEntity.ok(Map.of("message", "Deleted"));
    }

    @PostMapping("/{id}/request")
    public ResponseEntity<?> requestFoundItem(@PathVariable Long id, @AuthenticationPrincipal UserDetails principal) {
        User requester = userRepository.findByEmail(principal.getUsername()).orElseThrow();
        try {
            itemService.requestFoundItem(id, requester.getId());
            return ResponseEntity.ok(Map.of("message", "Request sent successfully"));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    public record FoundRequest(@NotBlank String itemType, @NotBlank String category, @NotBlank String location, LocalDate dateFound, String photoUrl) {}
}






