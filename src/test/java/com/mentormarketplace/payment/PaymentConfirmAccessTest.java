package com.mentormarketplace.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.mentormarketplace.booking.model.Booking;
import com.mentormarketplace.booking.model.Payment;
import com.mentormarketplace.booking.model.PaymentStatus;
import com.mentormarketplace.booking.repository.BookingRepository;
import com.mentormarketplace.booking.repository.PaymentRepository;
import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.config.PaymentProperties;
import com.mentormarketplace.mentor.model.Mentor;
import com.mentormarketplace.payment.cashfree.CashfreeProperties;
import com.mentormarketplace.payment.dto.PaymentConfirmRequest;
import com.mentormarketplace.payment.repository.PaymentTransactionRepository;
import com.mentormarketplace.payment.service.PaymentFulfillmentService;
import com.mentormarketplace.payment.service.impl.PaymentServiceImpl;
import com.mentormarketplace.user.model.User;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class PaymentConfirmAccessTest {

    private final UUID payerId = UUID.randomUUID();
    private final PaymentConfirmRequest request = new PaymentConfirmRequest(UUID.randomUUID(), "mock_1");
    private final PaymentRepository paymentRepository = mock(PaymentRepository.class);
    private final PaymentFulfillmentService fulfillment = mock(PaymentFulfillmentService.class);
    private final Payment payment = mock(Payment.class);

    @BeforeEach
    void setUp() {
        User payer = mock(User.class);
        when(payer.getId()).thenReturn(payerId);
        Booking booking = mock(Booking.class);
        when(booking.getMentee()).thenReturn(payer);
        when(booking.getMentor()).thenReturn(mock(Mentor.class));
        when(payment.getBooking()).thenReturn(booking);
        when(payment.getStatus()).thenReturn(PaymentStatus.INITIATED);
        when(paymentRepository.findById(request.paymentId())).thenReturn(Optional.of(payment));
        when(fulfillment.markPaid(any(), any(), any(), any())).thenReturn(payment);
    }

    @Test
    void refusesToMarkPaidUnlessMockConfirmIsSwitchedOn() {
        assertThrows(BadRequestException.class, () -> service(false).confirmPayment(request, payerId));
        verifyNoInteractions(fulfillment);
    }

    @Test
    void refusesSomeoneElsesPayment() {
        var ex = assertThrows(ResponseStatusException.class,
                () -> service(true).confirmPayment(request, UUID.randomUUID()));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verifyNoInteractions(fulfillment);
    }

    @Test
    void payerCanConfirmWhenMockConfirmIsSwitchedOn() {
        service(true).confirmPayment(request, payerId);
        verify(fulfillment).markPaid(any(), any(), any(), any());
    }

    private PaymentServiceImpl service(boolean mockConfirmEnabled) {
        return new PaymentServiceImpl(
                mock(BookingRepository.class),
                paymentRepository,
                mock(PaymentTransactionRepository.class),
                new PaymentProperties(new BigDecimal("15.0"), mockConfirmEnabled),
                fulfillment,
                new CashfreeProperties("sandbox", "", "", "", "", "", true));
    }
}
