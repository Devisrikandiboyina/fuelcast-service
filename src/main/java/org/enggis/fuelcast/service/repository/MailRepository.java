package org.enggis.fuelcast.service.repository;

import org.enggis.fuelcast.service.entity.MailEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface MailRepository extends JpaRepository<MailEntity, UUID> {
}

