package com.college.lostfound.controller;

import com.college.lostfound.dto.LostItemWithUserDto;
import com.college.lostfound.model.LostItem;
import com.college.lostfound.model.User;
import com.college.lostfound.repository.LostItemRepository;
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
@RequestMapping("/api/lost")
public class LostController {
    private final ItemService itemService;
    private final UserRepository userRepository;
    private final LostItemRepository lostItemRepository;

    public LostController(ItemService itemService, UserRepository userRepository, LostItemRepository lostItemRepository) {
        this.itemService = itemService;
        this.userRepository = userRepository;
        this.lostItemRepository = lostItemRepository;
    }

    @PostMapping
    public ResponseEntity<?> create(@AuthenticationPrincipal UserDetails principal, @RequestBody LostRequest req) {
        User user = userRepository.findByEmail(principal.getUsername()).orElseThrow();
        LostItem item = itemService.addLostItem(user.getId(), req.itemName(), req.category(), req.location(), req.dateLost(), req.photoUrl());
        return ResponseEntity.ok(Map.of("message", "Lost item added successfully", "id", item.getId()));
    }

    @GetMapping
    public List<LostItem> listAll() { return itemService.getAllLost(); }

    @GetMapping("/with-users")
    public List<LostItemWithUserDto> listAllWithUsers() {
        return lostItemRepository.findAllWithUser().stream()
                .map(LostItemWithUserDto::from)
                .collect(Collectors.toList());
    }

    @GetMapping("/{id}/details")
    public ResponseEntity<LostItemWithUserDto> getItemDetails(@PathVariable Long id) {
        return lostItemRepository.findByIdWithUser(id)
                .map(item -> ResponseEntity.ok(LostItemWithUserDto.from(item)))
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/user/{id}")
    public List<LostItem> listByUser(@PathVariable Long id) { return itemService.getLostByUser(id); }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id, @AuthenticationPrincipal UserDetails principal) {
        User user = userRepository.findByEmail(principal.getUsername()).orElseThrow();
        itemService.deleteLost(id, user.getId());
        return ResponseEntity.ok(Map.of("message", "Deleted"));
    }

    @PostMapping("/{id}/found")
    public ResponseEntity<?> markAsFound(@PathVariable Long id, @AuthenticationPrincipal UserDetails principal) {
        User finder = userRepository.findByEmail(principal.getUsername()).orElseThrow();
        try {
            itemService.markLostItemAsFound(id, finder.getId());
            return ResponseEntity.ok(Map.of("message", "Item marked as found successfully"));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    public record LostRequest(@NotBlank String itemName, @NotBlank String category, @NotBlank String location, LocalDate dateLost, String photoUrl) {}
}






