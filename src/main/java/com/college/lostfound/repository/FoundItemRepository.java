package com.college.lostfound.repository;

import com.college.lostfound.model.FoundItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FoundItemRepository extends JpaRepository<FoundItem, Long> {
    List<FoundItem> findByUserId(Long userId);
    
    @Query("SELECT f FROM FoundItem f JOIN FETCH f.user")
    List<FoundItem> findAllWithUser();
    
    @Query("SELECT f FROM FoundItem f JOIN FETCH f.user WHERE f.id = :id")
    Optional<FoundItem> findByIdWithUser(@Param("id") Long id);
}






