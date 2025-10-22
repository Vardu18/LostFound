package com.college.lostfound.dto;

import com.college.lostfound.model.FoundItem;
import java.time.LocalDate;

public record FoundItemWithUserDto(
    Long id,
    String itemType,
    String category,
    String location,
    LocalDate dateFound,
    String photoUrl,
    String userName,
    String userEmail
) {
    public static FoundItemWithUserDto from(FoundItem item) {
        return new FoundItemWithUserDto(
            item.getId(),
            item.getItemType(),
            item.getCategory(),
            item.getLocation(),
            item.getDateFound(),
            item.getPhotoUrl(),
            item.getUser().getName(),
            item.getUser().getEmail()
        );
    }
}