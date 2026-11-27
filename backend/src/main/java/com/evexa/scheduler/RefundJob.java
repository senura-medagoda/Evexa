package com.evexa.scheduler;

import com.evexa.service.RefundService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Turns REFUND_PENDING payments into real refunds, retrying failures a limited number of times. */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "evexa.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class RefundJob {

    private final RefundService refundService;

    @Scheduled(fixedDelayString = "${evexa.payhere.refund-scan-interval:PT1M}")
    public void run() {
        refundService.processPendingRefunds();
    }
}