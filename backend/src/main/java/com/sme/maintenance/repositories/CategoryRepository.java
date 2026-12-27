package com.sme.maintenance.repositories;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.sme.maintenance.entities.Category;
import com.sme.maintenance.room.Room;

public interface CategoryRepository extends JpaRepository<Category,Long>{
    // find methods for a single category
    Category findByRoom(Room room);
    Category findByTitleAndRoom(String title,Room room);

    //find methods for ALL categories
    List<Category> findAllByTitle(String title);

    List<Category> findAllByRoom(Room room);

    @Modifying
    @Query("DELETE FROM Category c WHERE c.room.id = :roomId")
    void deleteAllByRoomId(@Param("roomId") UUID roomId);
}
