package com.college.lostfound.controller;

import com.college.lostfound.dto.MatchNotificationDto;
import com.college.lostfound.model.Match;
import com.college.lostfound.model.MatchStatus;
import com.college.lostfound.model.User;
import com.college.lostfound.repository.MatchRepository;
import com.college.lostfound.repository.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    
    private final MatchRepository matchRepository;
    private final UserRepository userRepository;
    
    public NotificationController(MatchRepository matchRepository, UserRepository userRepository) {
        this.matchRepository = matchRepository;
        this.userRepository = userRepository;
    }
    
    @GetMapping("/lost")
    public List<MatchNotificationDto> getLostItemNotifications(@AuthenticationPrincipal UserDetails principal) {
        User user = userRepository.findByEmail(principal.getUsername()).orElseThrow();
        
        // Find matches where user's lost items have been found
        List<Match> matches = matchRepository.findByLostItemUserId(user.getId());
        
        return matches.stream()
                .map(MatchNotificationDto::fromLostItemMatch)
                .collect(Collectors.toList());
    }
    
    @GetMapping("/found")
    public List<MatchNotificationDto> getFoundItemNotifications(@AuthenticationPrincipal UserDetails principal) {
        User user = userRepository.findByEmail(principal.getUsername()).orElseThrow();
        
        // Find matches where user's found items have been claimed
        List<Match> matches = matchRepository.findByFoundItemUserId(user.getId());
        
        return matches.stream()
                .map(MatchNotificationDto::fromFoundItemMatch)
                .collect(Collectors.toList());
    }
    
    @GetMapping("/all")
    public List<MatchNotificationDto> getAllNotifications(@AuthenticationPrincipal UserDetails principal) {
        User user = userRepository.findByEmail(principal.getUsername()).orElseThrow();
        
        List<Match> lostMatches = matchRepository.findByLostItemUserId(user.getId());
        List<Match> foundMatches = matchRepository.findByFoundItemUserId(user.getId());
        
        return Stream.concat(
            lostMatches.stream().map(MatchNotificationDto::fromLostItemMatch),
            foundMatches.stream().map(MatchNotificationDto::fromFoundItemMatch)
        ).collect(Collectors.toList());
    }
    
    @PostMapping("/{matchId}/confirm")
    public ResponseEntity<?> confirmMatch(@PathVariable Long matchId, @AuthenticationPrincipal UserDetails principal) {
        User user = userRepository.findByEmail(principal.getUsername()).orElseThrow();
        
        Match match = matchRepository.findById(matchId)
            .orElseThrow(() -> new RuntimeException("Match not found"));
        
        // Verify user owns either the lost or found item in this match
        boolean isAuthorized = (match.getLostItem() != null && match.getLostItem().getUser().getId().equals(user.getId())) ||
                              (match.getFoundItem() != null && match.getFoundItem().getUser().getId().equals(user.getId()));
        
        if (!isAuthorized) {
            return ResponseEntity.status(403).body(Map.of("error", "Unauthorized"));
        }
        
        match.setStatus(MatchStatus.RESOLVED);
        matchRepository.save(match);
        
        return ResponseEntity.ok(Map.of("message", "Match confirmed successfully"));
    }
    
    @PostMapping("/{matchId}/reject")
    public ResponseEntity<?> rejectMatch(@PathVariable Long matchId, @AuthenticationPrincipal UserDetails principal) {
        User user = userRepository.findByEmail(principal.getUsername()).orElseThrow();
        
        Match match = matchRepository.findById(matchId)
            .orElseThrow(() -> new RuntimeException("Match not found"));
        
        // Verify user owns either the lost or found item in this match
        boolean isAuthorized = (match.getLostItem() != null && match.getLostItem().getUser().getId().equals(user.getId())) ||
                              (match.getFoundItem() != null && match.getFoundItem().getUser().getId().equals(user.getId()));
        
        if (!isAuthorized) {
            return ResponseEntity.status(403).body(Map.of("error", "Unauthorized"));
        }
        
        // Delete the match (reject it)
        matchRepository.delete(match);
        
        return ResponseEntity.ok(Map.of("message", "Match rejected"));
    }
}