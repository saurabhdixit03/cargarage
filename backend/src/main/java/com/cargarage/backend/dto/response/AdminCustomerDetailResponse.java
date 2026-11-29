package com.cargarage.backend.dto.response;

import java.util.List;

// One customer's full record for the staff: the summary plus every booking, newest first
public record AdminCustomerDetailResponse(
        AdminCustomerResponse customer,
        List<AppointmentResponse> bookings
) {
}
