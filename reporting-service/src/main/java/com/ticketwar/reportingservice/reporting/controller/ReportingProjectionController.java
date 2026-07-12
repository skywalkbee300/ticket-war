package com.ticketwar.reportingservice.reporting.controller;

import com.ticketwar.reportingservice.msa.kafka.ReportingEventProjectionStore;
import com.ticketwar.reportingservice.reporting.dto.ReportingGameProjectionRequestDto;
import com.ticketwar.reportingservice.reporting.dto.ReportingOperationalProjectionRequestDto;
import com.ticketwar.reportingservice.reporting.dto.ReportingSeatProjectionRequestDto;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/reporting/projections")
public class ReportingProjectionController {

  private final ReportingEventProjectionStore projectionStore;

  public ReportingProjectionController(ReportingEventProjectionStore projectionStore) {
    this.projectionStore = projectionStore;
  }

  @PostMapping("/games")
  public ResponseEntity<Void> syncGame(
      @Valid @RequestBody ReportingGameProjectionRequestDto request) {
    projectionStore.syncGameSnapshot(request);
    return ResponseEntity.noContent().build();
  }

  @PostMapping("/seats")
  public ResponseEntity<Void> syncSeats(
      @Valid @RequestBody ReportingSeatProjectionRequestDto request) {
    projectionStore.syncSeatSnapshots(request.seats());
    return ResponseEntity.noContent().build();
  }

  @PutMapping("/operational")
  public ResponseEntity<Void> syncOperational(
      @Valid @RequestBody ReportingOperationalProjectionRequestDto request) {
    projectionStore.syncOperationalSnapshot(request);
    return ResponseEntity.noContent().build();
  }
}
