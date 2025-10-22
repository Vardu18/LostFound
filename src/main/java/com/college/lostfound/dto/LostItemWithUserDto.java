package com.college.lostfound.dto;

import com.college.lostfound.model.LostItem;
import java.time.LocalDate;

public record LostItemWithUserDto(
    Long id,
    String itemName,
    String category,
    String location,
    LocalDate dateLost,
    String photoUrl,
    String userName,
    String userEmail
) {
    public static LostItemWithUserDto from(LostItem item) {
        return new LostItemWithUserDto(
            item.getId(),
            item.getItemName(),
            item.getCategory(),
            item.getLocation(),
            item.getDateLost(),
            item.getPhotoUrl(),
            item.getUser().getName(),
            item.getUser().getEmail()
        );
    }
}