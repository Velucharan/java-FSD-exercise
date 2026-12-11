package com.example.approvalflow.service;

import com.example.approvalflow.model.ApprovalRequest;
import com.example.approvalflow.repository.RequestRepository;
import org.springframework.stereotype.Service;

import java.time.Year;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class RequestNumberService {

    private final RequestRepository requestRepository;
    private final AtomicInteger counter = new AtomicInteger(0);
    private volatile boolean initialized = false;

    public RequestNumberService(RequestRepository requestRepository) {
        this.requestRepository = requestRepository;
    }

    /**
     * Generates a unique sequential request number like REQ-2026-000001
     * without introducing an extra database collection.
     */
    public synchronized String nextRequestNo() {
        int year = Year.now().getValue();
        String prefix = "REQ-" + year + "-";
        if (!initialized) {
            int maxSeq = 0;
            for (ApprovalRequest req : requestRepository.findAll()) {
                String reqNo = req.getRequestNo();
                if (reqNo != null && reqNo.startsWith(prefix)) {
                    try {
                        int seq = Integer.parseInt(reqNo.substring(prefix.length()));
                        if (seq > maxSeq) {
                            maxSeq = seq;
                        }
                    } catch (NumberFormatException ignored) {
                        // Ignore non-standard request numbers
                    }
                }
            }
            counter.set(maxSeq);
            initialized = true;
        }
        String candidate;
        do {
            candidate = String.format("%s%06d", prefix, counter.incrementAndGet());
        } while (requestRepository.existsByRequestNo(candidate));
        return candidate;
    }
}
