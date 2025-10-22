package com.college.lostfound.config;

import com.college.lostfound.model.FoundItem;
import com.college.lostfound.model.LostItem;
import com.college.lostfound.model.User;
import com.college.lostfound.repository.FoundItemRepository;
import com.college.lostfound.repository.LostItemRepository;
import com.college.lostfound.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.time.Instant;
import java.util.Arrays;

@Configuration
public class DataSeeder {

    @Bean
    CommandLineRunner seed(UserRepository users, LostItemRepository lostRepo, FoundItemRepository foundRepo, PasswordEncoder encoder) {
        return args -> {
            if (users.count() == 0) {
                // Create test users
                User u1 = users.save(User.builder()
                    .name("Alice Johnson")
                    .email("alice@college.edu")
                    .password(encoder.encode("password"))
                    .createdAt(Instant.now())
                    .build());

                User u2 = users.save(User.builder()
                    .name("Bob Smith")
                    .email("bob@college.edu")
                    .password(encoder.encode("password"))
                    .createdAt(Instant.now())
                    .build());

                // Create lost items
                lostRepo.saveAll(Arrays.asList(
                    LostItem.builder()
                        .itemName("Wallet")
                        .category("Accessories")
                        .location("Library")
                        .dateLost(LocalDate.now().minusDays(2))
                        .photoUrl("https://example.com/wallet.jpg")
                        .user(u1)
                        .build(),
                    LostItem.builder()
                        .itemName("Calculator")
                        .category("Electronics")
                        .location("Lab 3")
                        .dateLost(LocalDate.now().minusDays(1))
                        .photoUrl("https://example.com/calculator.jpg")
                        .user(u1)
                        .build(),
                    LostItem.builder()
                        .itemName("Textbook")
                        .category("Books")
                        .location("Student Center")
                        .dateLost(LocalDate.now().minusDays(3))
                        .user(u2)
                        .build()
                ));

                // Create found items
                foundRepo.saveAll(Arrays.asList(
                    FoundItem.builder()
                        .itemType("Wallet")
                        .category("Accessories")
                        .location("Library")
                        .dateFound(LocalDate.now())
                        .photoUrl("https://example.com/found-wallet.jpg")
                        .user(u2)
                        .build(),
                    FoundItem.builder()
                        .itemType("Phone")
                        .category("Electronics")
                        .location("Cafeteria")
                        .dateFound(LocalDate.now().minusDays(1))
                        .user(u1)
                        .build(),
                    FoundItem.builder()
                        .itemType("USB Drive")
                        .category("Electronics")
                        .location("Computer Lab")
                        .dateFound(LocalDate.now().minusDays(2))
                        .user(u2)
                        .build()
                ));
            }
        };
    }
}






