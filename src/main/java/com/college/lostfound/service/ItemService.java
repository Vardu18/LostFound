package com.college.lostfound.service;

import com.college.lostfound.model.*;
import com.college.lostfound.repository.FoundItemRepository;
import com.college.lostfound.repository.LostItemRepository;
import com.college.lostfound.repository.MatchRepository;
import com.college.lostfound.repository.UserRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
public class ItemService {
    private final LostItemRepository lostItemRepository;
    private final FoundItemRepository foundItemRepository;
    private final MatchRepository matchRepository;
    private final UserRepository userRepository;
    private final EmailService emailService;

    public ItemService(LostItemRepository lostItemRepository, FoundItemRepository foundItemRepository, MatchRepository matchRepository, UserRepository userRepository, EmailService emailService) {
        this.lostItemRepository = lostItemRepository;
        this.foundItemRepository = foundItemRepository;
        this.matchRepository = matchRepository;
        this.userRepository = userRepository;
        this.emailService = emailService;
    }

    @Transactional
    public LostItem addLostItem(Long userId, String name, String category, String location, LocalDate dateLost, String photoUrl) {
        User user = userRepository.findById(userId).orElseThrow();
        LostItem item = LostItem.builder()
                .itemName(name)
                .category(category)
                .location(location)
                .dateLost(dateLost)
                .photoUrl(photoUrl)
                .user(user)
                .build();
        return lostItemRepository.save(item);
    }

    @Transactional
    public FoundItem addFoundItem(Long userId, String type, String category, String location, LocalDate dateFound, String photoUrl) {
        User user = userRepository.findById(userId).orElseThrow();
        FoundItem item = FoundItem.builder()
                .itemType(type)
                .category(category)
                .location(location)
                .dateFound(dateFound)
                .photoUrl(photoUrl)
                .user(user)
                .build();
        FoundItem saved = foundItemRepository.save(item);
        checkForMatches(saved);
        return saved;
    }

    public List<LostItem> getAllLost() { return lostItemRepository.findAll(); }
    public List<FoundItem> getAllFound() { return foundItemRepository.findAll(); }
    public List<LostItem> getLostByUser(Long userId) { return lostItemRepository.findByUserId(userId); }
    public List<FoundItem> getFoundByUser(Long userId) { return foundItemRepository.findByUserId(userId); }

    @Transactional
    public void deleteLost(Long id, Long userId) { lostItemRepository.deleteById(id); }
    @Transactional
    public void deleteFound(Long id, Long userId) { foundItemRepository.deleteById(id); }

    private void checkForMatches(FoundItem found) {
        List<LostItem> lostItems = lostItemRepository.findAll();
        for (LostItem lost : lostItems) {
            boolean nameMatch = lost.getItemName() != null && found.getItemType() != null &&
                    lost.getItemName().trim().equalsIgnoreCase(found.getItemType().trim());
            boolean categoryMatch = lost.getCategory().equalsIgnoreCase(found.getCategory());
            boolean locationMatch = lost.getLocation().equalsIgnoreCase(found.getLocation());
            if ((nameMatch || categoryMatch) && locationMatch) {
                Match m = Match.builder()
                        .lostItem(lost)
                        .foundItem(found)
                        .status(MatchStatus.PENDING)
                        .build();
                matchRepository.save(m);
                notifyUsers(lost, found);
            }
        }
    }

    private void notifyUsers(LostItem lost, FoundItem found) {
        String subject = "Possible Match Found for Your Lost Item!";
        String bodyForLoser = "Your lost item \"" + lost.getItemName() + "\" may have been found.\n" +
                "Location: " + found.getLocation() + "\n" +
                "Category: " + found.getCategory() + "\n" +
                "Contact: " + found.getUser().getEmail();
        String bodyForFinder = "Your found item may match a lost report: \"" + lost.getItemName() + "\".\n" +
                "Location: " + lost.getLocation() + "\n" +
                "Category: " + lost.getCategory() + "\n" +
                "Contact: " + lost.getUser().getEmail();
        emailService.sendMatchEmail(lost.getUser().getEmail(), subject, bodyForLoser);
        emailService.sendMatchEmail(found.getUser().getEmail(), subject, bodyForFinder);
    }

    @Transactional
    public void markLostItemAsFound(Long lostItemId, Long finderId) {
        LostItem lostItem = lostItemRepository.findById(lostItemId)
            .orElseThrow(() -> new RuntimeException("Lost item not found"));
        
        User finder = userRepository.findById(finderId)
            .orElseThrow(() -> new RuntimeException("User not found"));
        
        // Create a match between the lost item and the finder
        Match match = Match.builder()
            .lostItem(lostItem)
            .foundItem(null) // No specific found item, just marking as found
            .status(MatchStatus.RESOLVED)
            .contactName(finder.getName())
            .contactEmail(finder.getEmail())
            .build();
        
        matchRepository.save(match);
        
        // Notify the original poster
        String subject = "Your Lost Item Has Been Found!";
        String body = "Good news! Someone has found your lost item \"" + lostItem.getItemName() + "\".\n" +
                     "Finder: " + finder.getName() + "\n" +
                     "Contact: " + finder.getEmail() + "\n" +
                     "Please reach out to coordinate the return.";
        
        emailService.sendMatchEmail(lostItem.getUser().getEmail(), subject, body);
    }

    @Transactional
    public void requestFoundItem(Long foundItemId, Long requesterId) {
        FoundItem foundItem = foundItemRepository.findById(foundItemId)
            .orElseThrow(() -> new RuntimeException("Found item not found"));
        
        User requester = userRepository.findById(requesterId)
            .orElseThrow(() -> new RuntimeException("User not found"));
        
        // Create a match request
        Match match = Match.builder()
            .lostItem(null) // No specific lost item, just a request
            .foundItem(foundItem)
            .status(MatchStatus.PENDING)
            .contactName(requester.getName())
            .contactEmail(requester.getEmail())
            .build();
        
        matchRepository.save(match);
        
        // Notify the finder
        String subject = "Someone is Requesting Your Found Item";
        String body = "Someone has requested the found item \"" + foundItem.getItemType() + "\" you posted.\n" +
                     "Requester: " + requester.getName() + "\n" +
                     "Contact: " + requester.getEmail() + "\n" +
                     "Please reach out to verify ownership and coordinate the return.";
        
        emailService.sendMatchEmail(foundItem.getUser().getEmail(), subject, body);
    }

    @Transactional
    public void markLostItemAsFoundByAnonymous(Long lostItemId, String finderName, String finderEmail) {
        LostItem lostItem = lostItemRepository.findById(lostItemId)
            .orElseThrow(() -> new RuntimeException("Lost item not found"));
        
        // Create a match between the lost item and the anonymous finder
        Match match = Match.builder()
            .lostItem(lostItem)
            .foundItem(null) // No specific found item, just marking as found
            .status(MatchStatus.RESOLVED)
            .contactName(finderName)
            .contactEmail(finderEmail)
            .build();
        
        matchRepository.save(match);
        
        // Notify the original poster
        String subject = "Your Lost Item Has Been Found!";
        String body = "Good news! Someone has found your lost item \"" + lostItem.getItemName() + "\".\n" +
                     "Finder: " + finderName + "\n" +
                     "Contact: " + finderEmail + "\n" +
                     "Please reach out to coordinate the return.";
        
        emailService.sendMatchEmail(lostItem.getUser().getEmail(), subject, body);
    }

    @Transactional
    public void requestFoundItemByAnonymous(Long foundItemId, String requesterName, String requesterEmail) {
        FoundItem foundItem = foundItemRepository.findById(foundItemId)
            .orElseThrow(() -> new RuntimeException("Found item not found"));
        
        // Create a match request
        Match match = Match.builder()
            .lostItem(null) // No specific lost item, just a request
            .foundItem(foundItem)
            .status(MatchStatus.PENDING)
            .contactName(requesterName)
            .contactEmail(requesterEmail)
            .build();
        
        matchRepository.save(match);
        
        // Notify the finder
        String subject = "Someone is Requesting Your Found Item";
        String body = "Someone has requested the found item \"" + foundItem.getItemType() + "\" you posted.\n" +
                     "Requester: " + requesterName + "\n" +
                     "Contact: " + requesterEmail + "\n" +
                     "Please reach out to verify ownership and coordinate the return.";
        
        emailService.sendMatchEmail(foundItem.getUser().getEmail(), subject, body);
    }
}






