package com.qrmenu.analytics.service;

import com.qrmenu.analytics.entity.AnalyticsEvent;
import com.qrmenu.analytics.repository.AnalyticsEventRepository;
import com.qrmenu.auth.entity.MenuVersion;
import com.qrmenu.auth.entity.Restaurant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class AnalyticsService {

    private final AnalyticsEventRepository analyticsEventRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordLandingView(Restaurant restaurant, String visitId, String ipAddress, String userAgent) {
        recordEvent("LANDING_VIEW", restaurant, null, visitId, ipAddress, userAgent, null);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordMenuOpen(Restaurant restaurant, MenuVersion.Language language, String visitId, String ipAddress, String userAgent) {
        recordEvent("MENU_OPEN", restaurant, language, visitId, ipAddress, userAgent, null);
    }

    public void recordEvent(String eventType, Restaurant restaurant, MenuVersion.Language language, String visitId, String ipAddress, String userAgent, String metadata) {
        if (restaurant == null || restaurant.getId() == null) {
            return;
        }
        if (!"LANDING_VIEW".equals(eventType) && !"MENU_OPEN".equals(eventType)) {
            throw new IllegalArgumentException("Unsupported analytics event type: " + eventType);
        }

        String normalizedVisitId = normalizeVisitId(visitId);
        if (normalizedVisitId != null) {
            LocalDateTime start = LocalDate.now().atStartOfDay();
            if (analyticsEventRepository.eventExistsForVisit(
                    eventType, restaurant.getId(), normalizedVisitId, language, start, start.plusDays(1))) {
                return;
            }
        }

        AnalyticsEvent event = AnalyticsEvent.builder()
                .eventType(eventType)
                .restaurantId(restaurant.getId())
                .companyId(restaurant.getCompany() != null ? restaurant.getCompany().getId() : null)
                .language(language)
                .visitId(normalizedVisitId)
                .ipHash(hashIp(ipAddress))
                .userAgent(userAgent)
                .metadata(metadata)
                .build();

        analyticsEventRepository.save(event);
        log.info("Analytics event: {} for restaurant {}", eventType, restaurant.getId());
    }

    private String normalizeVisitId(String visitId) {
        if (visitId == null || visitId.isBlank()) {
            return null;
        }
        String normalized = visitId.trim();
        return normalized.length() <= 100 ? normalized : normalized.substring(0, 100);
    }

    private String hashIp(String ipAddress) {
        if (ipAddress == null || ipAddress.isBlank()) {
            return null;
        }

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(ipAddress.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            return null;
        }
    }
}
