package com.college.lostfound.service;

import com.college.lostfound.model.FoundItem;
import com.college.lostfound.model.LostItem;
import com.college.lostfound.model.Match;
import com.college.lostfound.repository.FoundItemRepository;
import com.college.lostfound.repository.LostItemRepository;
import com.college.lostfound.repository.MatchRepository;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class DashboardService {
    private final LostItemRepository lostItemRepository;
    private final FoundItemRepository foundItemRepository;
    private final MatchRepository matchRepository;

    public DashboardService(LostItemRepository lostItemRepository, FoundItemRepository foundItemRepository, MatchRepository matchRepository) {
        this.lostItemRepository = lostItemRepository;
        this.foundItemRepository = foundItemRepository;
        this.matchRepository = matchRepository;
    }

    public Map<String, Object> getDashboard(Long userId) {
        List<LostItem> lost = lostItemRepository.findByUserId(userId);
        List<FoundItem> found = foundItemRepository.findByUserId(userId);
        List<Match> matches = matchRepository.findByLostItemUserIdOrFoundItemUserId(userId, userId);
        Map<String, Object> map = new HashMap<>();
        map.put("lost", lost);
        map.put("found", found);
        map.put("matches", matches);
        return map;
    }
}






