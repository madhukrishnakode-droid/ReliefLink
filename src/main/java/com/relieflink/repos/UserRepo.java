package com.relieflink.repos;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.relieflink.models.Role;
import com.relieflink.models.User;

import jakarta.persistence.LockModeType;

@Repository
public interface UserRepo extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

	Optional<User> findByEmail(String email);

	boolean existsByEmail(String email);

	Page<User> findByRole(Role role, Pageable pageable);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT u FROM User u WHERE u.id = :id")
	Optional<User> findByIdForUpdate(@Param("id") Long id);

	long countByRole(Role role);

	long countByRoleAndActiveTrue(Role role);

	long countByActiveTrue();

	long countByActiveFalse();

	java.util.List<User> findByRoleOrderByNameAsc(Role role);

	java.util.List<User> findByRoleAndActiveTrueOrderByNameAsc(Role role);
}
