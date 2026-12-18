package com.sample.reliefLink.partner.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import com.sample.reliefLink.*;
import com.sample.reliefLink.partner.entity.PartnerOrganization;
import java.util.Optional;

@Repository
public interface PartnerRepository extends JpaRepository<PartnerOrganization, Long> {
    Optional<PartnerOrganization> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
}
