package com.college.lostfound.repository;

import com.college.lostfound.model.LostItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LostItemRepository extends JpaRepository<LostItem, Long> {
    List<LostItem> findByUserId(Long userId);
    
    @Query("SELECT l FROM LostItem l JOIN FETCH l.user")
    List<LostItem> findAllWithUser();
    
    @Query("SELECT l FROM LostItem l JOIN FETCH l.user WHERE l.id = :id")
    Optional<LostItem> findByIdWithUser(@Param("id") Long id);
}






