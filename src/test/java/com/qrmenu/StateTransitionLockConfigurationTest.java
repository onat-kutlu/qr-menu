package com.qrmenu;

import com.qrmenu.auth.repository.RestaurantApprovalRequestRepository;
import com.qrmenu.menu.repository.MenuVersionRepository;
import com.qrmenu.restaurant.repository.RestaurantRepository;
import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.Lock;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class StateTransitionLockConfigurationTest {

    @Test
    void stateTransitionLookupsUsePessimisticWriteLocks() throws Exception {
        assertPessimisticWriteLock(
                MenuVersionRepository.class.getMethod("findByIdForUpdate", Long.class));
        assertPessimisticWriteLock(
                RestaurantApprovalRequestRepository.class.getMethod("findByIdForUpdate", Long.class));
        assertPessimisticWriteLock(
                RestaurantRepository.class.getMethod("findByIdForUpdate", Long.class));
    }

    @Test
    void publishingLocksThePriorLiveMenuLookup() throws Exception {
        Method method = MenuVersionRepository.class.getMethod(
                "findAllLiveByRestaurantAndLanguage",
                com.qrmenu.auth.entity.Restaurant.class,
                com.qrmenu.auth.entity.MenuVersion.Language.class);

        assertPessimisticWriteLock(method);
    }

    private void assertPessimisticWriteLock(Method method) {
        Lock lock = method.getAnnotation(Lock.class);
        assertNotNull(lock);
        assertEquals(LockModeType.PESSIMISTIC_WRITE, lock.value());
    }
}
