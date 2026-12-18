package com.relieflink.repos;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.relieflink.models.Notification;

@Repository
public interface NotificationRepo extends JpaRepository<Notification, Long>, JpaSpecificationExecutor<Notification> {

	Page<Notification> findAll(Specification<Notification> spec, Pageable pageable);

	long countByRecipientId(Long recipientId);

	long countByRecipientIdAndIsReadFalse(Long recipientId);

	Optional<Notification> findByIdAndRecipientId(Long id, Long recipientId);

	boolean existsByRecipientIdAndEventKey(Long recipientId, String eventKey);

	List<Notification> findTop5ByRecipientIdOrderByCreatedAtDescIdDesc(Long recipientId);

	@Modifying
	@Query("UPDATE Notification n SET n.isRead = true, n.readAt = :readAt WHERE n.id = :id AND n.recipient.id = :recipientId AND n.isRead = false")
	int markAsReadByIdAndRecipientId(@Param("id") Long id, @Param("recipientId") Long recipientId, @Param("readAt") LocalDateTime readAt);

	@Modifying
	@Query("UPDATE Notification n SET n.isRead = true, n.readAt = :readAt WHERE n.recipient.id = :recipientId AND n.isRead = false")
	int markAllAsReadByRecipientId(@Param("recipientId") Long recipientId, @Param("readAt") LocalDateTime readAt);
}
