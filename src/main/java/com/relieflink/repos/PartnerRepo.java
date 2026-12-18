package com.relieflink.repos;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.relieflink.models.PartnerOrganization;

@Repository
public interface PartnerRepo extends JpaRepository<PartnerOrganization, Long> {

}
