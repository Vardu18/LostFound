package com.college.lostfound.dto;

import com.college.lostfound.model.Match;
import com.college.lostfound.model.MatchStatus;
import java.time.LocalDate;

public record MatchNotificationDto(
    Long matchId,
    Long itemId,
    String itemName,
    String itemType, // "lost" or "found"
    String category,
    String location,
    LocalDate date,
    String photoUrl,
    String otherUserName,
    String otherUserEmail,
    MatchStatus status,
    String message
) {
    public static MatchNotificationDto fromLostItemMatch(Match match) {
        var lostItem = match.getLostItem();
        var otherUser = match.getFoundItem() != null ? 
            match.getFoundItem().getUser() : null;
        
        // Use contact info from match if it's an anonymous report
        String userName = match.getContactName() != null ? match.getContactName() : 
                         (otherUser != null ? otherUser.getName() : "Someone");
        String userEmail = match.getContactEmail() != null ? match.getContactEmail() : 
                          (otherUser != null ? otherUser.getEmail() : "");
        
        return new MatchNotificationDto(
            match.getId(),
            lostItem.getId(),
            lostItem.getItemName(),
            "lost",
            lostItem.getCategory(),
            lostItem.getLocation(),
            lostItem.getDateLost(),
            lostItem.getPhotoUrl(),
            userName,
            userEmail,
            match.getStatus(),
            "Someone reported they found your lost item!"
        );
    }
    
    public static MatchNotificationDto fromFoundItemMatch(Match match) {
        var foundItem = match.getFoundItem();
        var otherUser = match.getLostItem() != null ? 
            match.getLostItem().getUser() : null;
        
        // Use contact info from match if it's an anonymous claim
        String userName = match.getContactName() != null ? match.getContactName() : 
                         (otherUser != null ? otherUser.getName() : "Someone");
        String userEmail = match.getContactEmail() != null ? match.getContactEmail() : 
                          (otherUser != null ? otherUser.getEmail() : "");
        
        return new MatchNotificationDto(
            match.getId(),
            foundItem.getId(),
            foundItem.getItemType(),
            "found",
            foundItem.getCategory(),
            foundItem.getLocation(),
            foundItem.getDateFound(),
            foundItem.getPhotoUrl(),
            userName,
            userEmail,
            match.getStatus(),
            "Someone is claiming your found item!"
        );
    }
}