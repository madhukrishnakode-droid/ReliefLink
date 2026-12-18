package com.relieflink.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.relieflink.models.ResourceOffer;

@Repository
public interface ResourceOfferRepo extends JpaRepository<ResourceOffer, Long> {

}
