package com.relieflink.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.relieflink.models.AidNeed;

@Repository
public interface AidNeedRepo extends JpaRepository<AidNeed, Long> {

}
