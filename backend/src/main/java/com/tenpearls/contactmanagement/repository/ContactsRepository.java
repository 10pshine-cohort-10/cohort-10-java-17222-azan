package com.tenpearls.contactmanagement.repository;

import com.tenpearls.contactmanagement.model.Contact;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ContactsRepository extends JpaRepository<Contact, Long> {
    @Query("SELECT c FROM Contact c WHERE c.user.id = :userId AND c.phone = :phone")
    Optional<Contact> findByUserIdAndPhone(@Param("userId") Long userId, @Param("phone") String phone);

    @Query("SELECT c FROM Contact c WHERE c.id = :id AND c.user.id = :userId")
    Optional<Contact> findByIdAndUserId(@Param("id") Long id, @Param("userId") Long userId);

    @Query("SELECT c FROM Contact c WHERE c.user.id = :userId ORDER BY c.id ASC")
    Page<Contact> findAllByUserId(@Param("userId") Long userId, Pageable pageable);

    @Query("SELECT c FROM Contact c WHERE c.user.id = :userId ORDER BY c.id ASC")
    List<Contact> findAllByUserIdOrderByIdAsc(@Param("userId") Long userId);

    @Query("SELECT c.phone FROM Contact c WHERE c.user.id = :userId AND c.phone IS NOT NULL")
    List<String> findAllPhonesByUserId(@Param("userId") Long userId);

    @Query("SELECT COUNT(c) FROM Contact c WHERE c.user.id = :userId")
    long countByUserId(@Param("userId") Long userId);

    @Modifying
    @Query("DELETE FROM Contact c WHERE c.user.id = :userId")
    int deleteAllByUserId(@Param("userId") Long userId);
}


