package com.college.lostfound.repository;

import com.college.lostfound.model.Match;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MatchRepository extends JpaRepository<Match, Long> {
    List<Match> findByLostItemUserIdOrFoundItemUserId(Long lostUserId, Long foundUserId);
    List<Match> findByLostItemUserId(Long userId);
    List<Match> findByFoundItemUserId(Long userId);
}






