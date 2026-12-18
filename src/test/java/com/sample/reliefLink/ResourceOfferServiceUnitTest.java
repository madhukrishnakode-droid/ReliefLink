package com.sample.reliefLink;

import com.sample.reliefLink.audit.service.AuditService;
import com.sample.reliefLink.exception.BadRequestException;
import com.sample.reliefLink.exception.ForbiddenOperationException;
import com.sample.reliefLink.exception.InsufficientQuantityException;
import com.sample.reliefLink.offer.dto.ResourceOfferRequestDTO;
import com.sample.reliefLink.offer.dto.ResourceQuantityUpdateDTO;
import com.sample.reliefLink.offer.entity.ResourceOffer;
import com.sample.reliefLink.offer.enums.OfferStatus;
import com.sample.reliefLink.offer.enums.ResourceCategory;
import com.sample.reliefLink.offer.repository.ResourceOfferRepository;
import com.sample.reliefLink.offer.service.ResourceOfferService;
import com.sample.reliefLink.partner.entity.PartnerOrganization;
import com.sample.reliefLink.partner.enums.VerificationStatus;
import com.sample.reliefLink.partner.repository.PartnerRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ResourceOfferServiceUnitTest {

    @Mock private ResourceOfferRepository offerRepository;
    @Mock private PartnerRepository partnerRepository;
    @Mock private AuditService auditService;

    @InjectMocks private ResourceOfferService offerService;

    @Test
    void createOfferRejectsPendingPartner() {
        PartnerOrganization pending = new PartnerOrganization();
        pending.setId(1L);
        pending.setVerificationStatus(VerificationStatus.PENDING);
        when(partnerRepository.findById(1L)).thenReturn(Optional.of(pending));

        ResourceOfferRequestDTO req = new ResourceOfferRequestDTO();
        req.setCategory(ResourceCategory.FOOD);
        req.setQuantity(new BigDecimal("10"));
        req.setUnit("kg");
        req.setArea("North");
        req.setAvailableFrom(LocalDateTime.now());
        req.setAvailableUntil(LocalDateTime.now().plusDays(1));

        assertThatThrownBy(() -> offerService.createOffer(1L, req, "org@test.org"))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void createOfferRejectsInvalidWindow() {
        PartnerOrganization verified = new PartnerOrganization();
        verified.setId(1L);
        verified.setVerificationStatus(VerificationStatus.VERIFIED);
        when(partnerRepository.findById(1L)).thenReturn(Optional.of(verified));

        ResourceOfferRequestDTO req = new ResourceOfferRequestDTO();
        req.setCategory(ResourceCategory.WATER);
        req.setQuantity(new BigDecimal("10"));
        req.setUnit("litres");
        req.setArea("South");
        LocalDateTime now = LocalDateTime.now();
        req.setAvailableFrom(now.plusDays(2));
        req.setAvailableUntil(now.plusDays(1));

        assertThatThrownBy(() -> offerService.createOffer(1L, req, "org@test.org"))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void updateQuantityPreservesCommittedStockAndRejectsLowerAmount() {
        PartnerOrganization verified = new PartnerOrganization();
        verified.setId(1L);
        verified.setName("Aid Org");

        ResourceOffer offer = new ResourceOffer();
        offer.setId(5L);
        offer.setPartner(verified);
        offer.setCategory(ResourceCategory.FOOD);
        offer.setQuantity(new BigDecimal("100"));
        offer.setAvailableQuantity(new BigDecimal("60"));
        offer.setUnit("kg");
        offer.setArea("East");
        offer.setAvailableFrom(LocalDateTime.now().minusHours(1));
        offer.setAvailableUntil(LocalDateTime.now().plusDays(2));
        offer.setStatus(OfferStatus.PARTIALLY_ALLOCATED);

        when(offerRepository.findForUpdate(5L, 1L)).thenReturn(Optional.of(offer));

        ResourceQuantityUpdateDTO tooLow = new ResourceQuantityUpdateDTO();
        tooLow.setQuantity(new BigDecimal("30"));

        assertThatThrownBy(() -> offerService.updateQuantity(5L, 1L, tooLow, "org@test.org"))
                .isInstanceOf(InsufficientQuantityException.class);

        ResourceQuantityUpdateDTO validIncrease = new ResourceQuantityUpdateDTO();
        validIncrease.setQuantity(new BigDecimal("150"));
        when(offerRepository.save(any(ResourceOffer.class))).thenAnswer(inv -> inv.getArgument(0));

        var updated = offerService.updateQuantity(5L, 1L, validIncrease, "org@test.org");
        assertThat(updated.getAvailableQuantity()).isEqualByComparingTo("110");
        assertThat(updated.getCommittedQuantity()).isEqualByComparingTo("40");
        assertThat(updated.getStatus()).isEqualTo(OfferStatus.PARTIALLY_ALLOCATED);
        verify(auditService).recordUserAction(any(), any(), any(), any(), any(), any());
    }
}
