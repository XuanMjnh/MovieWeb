package com.streaming.movieplatform.repository;

import com.streaming.movieplatform.entity.Director;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DirectorRepository extends JpaRepository<Director, Long> {
    List<Director> findAllByOrderByNameAsc();
}
