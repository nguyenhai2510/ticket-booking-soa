package com.ticketbooking.booking_service;

import com.ticketbooking.booking_service.client.dto.EventDetailDto;
import com.ticketbooking.booking_service.client.dto.TicketCategoryDto;
import com.ticketbooking.booking_service.dto.CreateBookingItemRequest;
import com.ticketbooking.booking_service.dto.CreateBookingRequest;
import com.ticketbooking.booking_service.exception.InvalidBookingRequestException;
import com.ticketbooking.booking_service.service.BookingValidationService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SqaQuantityBoundaryTests {

	@Test
	void BVA01() {
		check(0, "Each ticket quantity must be positive");
	}

	@Test
	void BVA02() {
		check(1, null);
	}

	@Test
	void BVA03() {
		check(2, null);
	}

	@Test
	void BVA04() {
		check(9, null);
	}

	@Test
	void BVA05() {
		check(10, null);
	}

	@Test
	void BVA06() {
		check(11, "A booking may contain at most 10 tickets");
	}

	private void check(int quantity, String expectedError) {
		var category = new TicketCategoryDto();
		category.setId(UUID.randomUUID());
		category.setAvailableQuantity(20);
		category.setPrice(BigDecimal.valueOf(50000));
		var event = new EventDetailDto();
		event.setId(UUID.randomUUID());
		event.setPublicationStatus("PUBLISHED");
		event.setSalesStartAt(Instant.now().minusSeconds(3600));
		event.setSalesEndAt(Instant.now().plusSeconds(3600));
		event.setTicketCategories(List.of(category));

		var item = new CreateBookingItemRequest();
		item.setTicketCategoryId(category.getId());
		item.setQuantity(quantity);
		var request = new CreateBookingRequest();
		request.setEventId(event.getId());
		request.setItems(List.of(item));
		var service = new BookingValidationService();
		if (expectedError != null) {
			var error = assertThrows(InvalidBookingRequestException.class,
					() -> service.validateAgainstEvent(request, event));
			System.out.println("quantity=" + quantity + " rejected: " + error.getMessage());
			assertEquals(expectedError, error.getMessage());
			return;
		}
		var result = service.validateAgainstEvent(request, event);
		System.out.println("quantity=" + quantity + " accepted: " + result.totalAmount());
		assertEquals(1, result.lines().size());
		assertEquals(quantity, result.lines().get(0).quantity());
		assertEquals(0, BigDecimal.valueOf(50000L * quantity).compareTo(result.totalAmount()));
	}

	@Test
	void BVA07() {
		checkMultipleCategories(4, 5, 3000000, null);
	}

	@Test
	void BVA08() {
		checkMultipleCategories(5, 5, 3500000, null);
	}

	@Test
	void BVA09() {
		checkMultipleCategories(6, 5, 0,
				"A booking may contain at most 10 tickets");
	}

	private void checkMultipleCategories(
			int vipQuantity,
			int standardQuantity,
			long expectedAmount,
			String expectedError) {

		// ARRANGE - Chuẩn bị hạng vé VIP
		var vip = new TicketCategoryDto();
		vip.setId(UUID.randomUUID());
		vip.setName("VIP");
		vip.setAvailableQuantity(20);
		vip.setPrice(BigDecimal.valueOf(500000));

		// Chuẩn bị hạng vé Standard
		var standard = new TicketCategoryDto();
		standard.setId(UUID.randomUUID());
		standard.setName("Standard");
		standard.setAvailableQuantity(20);
		standard.setPrice(BigDecimal.valueOf(200000));

		// Chuẩn bị sự kiện
		var event = new EventDetailDto();
		event.setId(UUID.randomUUID());
		event.setPublicationStatus("PUBLISHED");
		event.setSalesStartAt(Instant.now().minusSeconds(3600));
		event.setSalesEndAt(Instant.now().plusSeconds(3600));
		event.setTicketCategories(List.of(vip, standard));

		// Tạo yêu cầu đặt vé VIP
		var vipItem = new CreateBookingItemRequest();
		vipItem.setTicketCategoryId(vip.getId());
		vipItem.setQuantity(vipQuantity);

		// Tạo yêu cầu đặt vé Standard
		var standardItem = new CreateBookingItemRequest();
		standardItem.setTicketCategoryId(standard.getId());
		standardItem.setQuantity(standardQuantity);

		// Gộp hai hạng vé vào cùng một đơn
		var request = new CreateBookingRequest();
		request.setEventId(event.getId());
		request.setItems(List.of(vipItem, standardItem));

		var service = new BookingValidationService();

		// ACT & ASSERT - Trường hợp không hợp lệ
		if (expectedError != null) {
			var error = assertThrows(
					InvalidBookingRequestException.class,
					() -> service.validateAgainstEvent(request, event));

			assertEquals(expectedError, error.getMessage());

			System.out.println("VIP=" + vipQuantity
					+ ", Standard=" + standardQuantity
					+ ", rejected: " + error.getMessage());
			return;
		}

		// ACT - Thực thi trường hợp hợp lệ
		var result = service.validateAgainstEvent(request, event);

		// ASSERT - Kiểm tra số hạng vé
		assertEquals(2, result.lines().size());

		// Kiểm tra số lượng từng hạng
		assertTrue(result.lines().stream().anyMatch(line -> line.ticketCategoryId().equals(vip.getId())
				&& line.quantity() == vipQuantity));

		assertTrue(result.lines().stream().anyMatch(line -> line.ticketCategoryId().equals(standard.getId())
				&& line.quantity() == standardQuantity));

		// Kiểm tra tổng tiền
		assertEquals(0, BigDecimal.valueOf(expectedAmount)
				.compareTo(result.totalAmount()));

		System.out.println("VIP=" + vipQuantity
				+ ", Standard=" + standardQuantity
				+ ", accepted: " + result.totalAmount());
	}
}
