package com.ticketwar.notificationservice.user.repository;

import com.ticketwar.notificationservice.user.entity.UserAccount;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {}
