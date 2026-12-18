package com.ticketbooking.event_service;

import com.ticketbooking.event_service.dto.InventoryItemRequest;
import com.ticketbooking.event_service.dto.InventoryRequest;
import com.ticketbooking.event_service.entity.Event;
import com.ticketbooking.event_service.entity.TicketCategory;
import com.ticketbooking.event_service.repository.EventRepository;
import com.ticketbooking.event_service.repository.TicketCategoryRepository;
import com.ticketbooking.event_service.service.InventoryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class InventoryIntegrationTests {

	@Autowired
	InventoryService inventory;

	@Autowired
	EventRepository events;

	@Autowired
	TicketCategoryRepository categories;

	@Autowired
	JdbcTemplate db;

	@Autowired
	com.ticketbooking.event_service.service.EventDraftService drafts;

	@Autowired
	com.ticketbooking.event_service.service.EventChangeService changes;

	@Test
	void onlyPaidRecoveryCanReserveAfterSalesClose() {
		var event = fixture(2);
		UUID category = event.getTicketCategories().get(0).getId();
		UUID original = UUID.randomUUID(), recovery = UUID.randomUUID();
		try {
			db.update("UPDATE events SET sales_end_at=CURRENT_TIMESTAMP-interval '1 second' WHERE id=?", event.getId());
			assertThrows(IllegalArgumentException.class, () -> inventory.reserve(request(original, category, 1)));
			var retry = request(recovery, category, 1);
			retry.setRecovery(true);
			inventory.reserve(retry);
			assertEquals(1, categories.findById(category).orElseThrow().getAvailableQuantity());
			db.update("UPDATE events SET publication_status='CANCELLED' WHERE id=?", event.getId());
			var anotherRetry = request(UUID.randomUUID(), category, 1);
			anotherRetry.setRecovery(true);
			assertThrows(IllegalArgumentException.class, () -> inventory.reserve(anotherRetry));
		}
		finally {
			db.update("DELETE FROM inventory_reservations WHERE booking_id IN (?,?)", original, recovery);
			events.deleteById(event.getId());
		}
	}

	@org.junit.jupiter.api.RepeatedTest(5)
	void cancellationAndReservationAreSerialized() throws Exception {
		var event = fixture(1);
		UUID category = event.getTicketCategories().get(0).getId();
		UUID booking = UUID.randomUUID();
		var pool = Executors.newFixedThreadPool(2);
		var start = new CountDownLatch(1);
		try {
			var held = pool.submit(() -> {
				start.await();
				try {
					inventory.reserve(request(booking, category, 1));
					return true;
				}
				catch (IllegalArgumentException ex) {
					return false;
				}
			});
			var cancelled = pool.submit(() -> {
				start.await();
				changes.change(event.getId(), UUID.randomUUID(),
						new com.ticketbooking.event_service.service.EventChangeService.ChangeRequest(event.getVersion(),
								true, "Weather", null, null, null, null),
						true);
				return null;
			});
			start.countDown();
			boolean reserved = held.get(30, TimeUnit.SECONDS);
			cancelled.get(30, TimeUnit.SECONDS);
			assertEquals(reserved ? 0 : 1, categories.findById(category).orElseThrow().getAvailableQuantity());
			assertThrows(IllegalArgumentException.class,
					() -> inventory.reserve(request(UUID.randomUUID(), category, 1)));
			if (reserved) {
				inventory.release(request(booking, category, 1));
				assertEquals(1, categories.findById(category).orElseThrow().getAvailableQuantity());
			}
		}
		finally {
			pool.shutdownNow();
			db.update("DELETE FROM inventory_reservations WHERE booking_id=?", booking);
			db.update("DELETE FROM event_changes WHERE event_id=?", event.getId());
			events.deleteById(event.getId());
		}
	}

	@Test
	void capacityKeepsHeldStockAndReturnedStockConsistent() {
		var event = fixture(5);
		UUID category = event.getTicketCategories().get(0).getId();
		UUID booking = UUID.randomUUID();
		try {
			inventory.reserve(request(booking, category, 3));
			assertThrows(org.springframework.web.server.ResponseStatusException.class,
					() -> drafts.updateCapacity(event.getId(), category, 2));
			drafts.updateCapacity(event.getId(), category, 3);
			assertEquals(0, categories.findById(category).orElseThrow().getAvailableQuantity());
			drafts.updateCapacity(event.getId(), category, 7);
			assertEquals(4, categories.findById(category).orElseThrow().getAvailableQuantity());
			inventory.release(request(booking, category, 3));
			assertEquals(7, categories.findById(category).orElseThrow().getAvailableQuantity());
			drafts.updateCapacity(event.getId(), category, 0);
			assertEquals(0, categories.findById(category).orElseThrow().getAvailableQuantity());
		}
		finally {
			db.update("DELETE FROM inventory_reservations WHERE booking_id = ?", booking);
			events.deleteById(event.getId());
		}
	}

	@Test
	void capacityReductionAndReservationSerializeOnTheSameStockRow() throws Exception {
		var event = fixture(2);
		UUID category = event.getTicketCategories().get(0).getId();
		UUID booking = UUID.randomUUID();
		var pool = Executors.newFixedThreadPool(2);
		var start = new CountDownLatch(1);
		try {
			var reservation = pool.submit(() -> {
				start.await();
				try {
					inventory.reserve(request(booking, category, 2));
					return true;
				}
				catch (com.ticketbooking.event_service.exception.InsufficientInventoryException ex) {
					return false;
				}
			});
			var reduction = pool.submit(() -> {
				start.await();
				try {
					drafts.updateCapacity(event.getId(), category, 1);
					return true;
				}
				catch (org.springframework.web.server.ResponseStatusException ex) {
					return false;
				}
			});
			start.countDown();
			assertNotEquals(reservation.get(30, TimeUnit.SECONDS), reduction.get(30, TimeUnit.SECONDS));
			var stored = categories.findById(category).orElseThrow();
			assertTrue(stored.getAvailableQuantity() >= 0);
			assertTrue(stored.getAvailableQuantity() <= stored.getTotalQuantity());
		}
		finally {
			pool.shutdownNow();
			db.update("DELETE FROM inventory_reservations WHERE booking_id = ?", booking);
			events.deleteById(event.getId());
		}
	}

	@Test
	void newHoldIsUnaffectedByLateReleaseOfOriginalHold() {
		var event = fixture(2);
		UUID category = event.getTicketCategories().get(0).getId();
		UUID original = UUID.randomUUID();
		UUID retry = UUID.randomUUID();
		try {
			inventory.reserve(request(original, category, 2));
			inventory.release(request(original, category, 2));
			inventory.reserve(request(retry, category, 2));
			inventory.release(request(original, category, 2));
			inventory.reserve(request(retry, category, 2));
			assertEquals(0, categories.findById(category).orElseThrow().getAvailableQuantity());
			assertEquals("RESERVED", inventory.status(retry).state());
		}
		finally {
			db.update("DELETE FROM inventory_reservations WHERE booking_id IN (?, ?)", original, retry);
			events.deleteById(event.getId());
		}
	}

	@Test
	void twentyBuyersCompeteForTenTickets() throws Exception {
		var event = fixture(10);
		UUID categoryId = event.getTicketCategories().get(0).getId();
		var ids = new ArrayList<UUID>();
		for (int i = 0; i < 20; i++)
			ids.add(UUID.randomUUID());
		var executor = Executors.newFixedThreadPool(20);
		var gate = new CountDownLatch(1);
		try {
			var futures = ids.stream().map(id -> executor.submit(() -> {
				gate.await();
				try {
					inventory.reserve(request(id, categoryId, 1));
					return true;
				}
				catch (com.ticketbooking.event_service.exception.InsufficientInventoryException ex) {
					return false;
				}
			})).toList();
			gate.countDown();
			int successes = 0;
			for (var future : futures)
				if (future.get(30, TimeUnit.SECONDS))
					successes++;
			assertEquals(10, successes);
			assertEquals(0, categories.findById(categoryId).orElseThrow().getAvailableQuantity());
		}
		finally {
			executor.shutdownNow();
			ids.forEach(id -> db.update("DELETE FROM inventory_reservations WHERE booking_id = ?", id));
			events.deleteById(event.getId());
		}
	}

	@Test
	void replayAndUnprovenReleaseCannotIncreaseInventory() {
		var event = fixture(5);
		UUID categoryId = event.getTicketCategories().get(0).getId();
		UUID bookingId = UUID.randomUUID();
		try {
			var request = request(bookingId, categoryId, 2);
			inventory.reserve(request);
			inventory.reserve(request);
			assertEquals(3, categories.findById(categoryId).orElseThrow().getAvailableQuantity());
			assertThrows(IllegalArgumentException.class, () -> inventory.release(request(bookingId, categoryId, 1)));
			inventory.release(request);
			inventory.release(request);
			assertEquals(5, categories.findById(categoryId).orElseThrow().getAvailableQuantity());
			assertThrows(IllegalArgumentException.class, () -> inventory.reserve(request));
		}
		finally {
			db.update("DELETE FROM inventory_reservations WHERE booking_id = ?", bookingId);
			events.deleteById(event.getId());
		}
	}

	@Test
	void releaseBeforeReserveCreatesTombstoneWithoutAddingStock() {
		var event = fixture(5);
		UUID categoryId = event.getTicketCategories().get(0).getId();
		UUID bookingId = UUID.randomUUID();
		try {
			var request = request(bookingId, categoryId, 2);
			assertThrows(IllegalArgumentException.class, () -> inventory.release(request));
			inventory.abandon(request);
			assertThrows(IllegalArgumentException.class, () -> inventory.reserve(request));
			assertEquals(5, categories.findById(categoryId).orElseThrow().getAvailableQuantity());
		}
		finally {
			db.update("DELETE FROM inventory_reservations WHERE booking_id = ?", bookingId);
			events.deleteById(event.getId());
		}
	}

	@Test
	void simultaneousReleaseIsAppliedOnce() throws Exception {
		var event = fixture(5);
		UUID categoryId = event.getTicketCategories().get(0).getId();
		UUID bookingId = UUID.randomUUID();
		var executor = Executors.newFixedThreadPool(2);
		try {
			var request = request(bookingId, categoryId, 2);
			inventory.reserve(request);
			var gate = new CountDownLatch(1);
			var first = executor.submit(() -> {
				gate.await();
				inventory.release(request);
				return null;
			});
			var second = executor.submit(() -> {
				gate.await();
				inventory.release(request);
				return null;
			});
			gate.countDown();
			first.get(20, TimeUnit.SECONDS);
			second.get(20, TimeUnit.SECONDS);
			assertEquals(5, categories.findById(categoryId).orElseThrow().getAvailableQuantity());
		}
		finally {
			executor.shutdownNow();
			db.update("DELETE FROM inventory_reservations WHERE booking_id = ?", bookingId);
			events.deleteById(event.getId());
		}
	}

	@Test
	void insufficientOneCategoryRollsBackAllCategoriesAndLedger() {
		var event = fixture(5);
		var second = new TicketCategory();
		second.setName("second");
		second.setPrice(BigDecimal.TEN);
		second.setTotalQuantity(5);
		second.setAvailableQuantity(5);
		second.setEvent(event);
		second = categories.saveAndFlush(second);
		UUID firstId = event.getTicketCategories().get(0).getId();
		UUID secondId = second.getId();
		UUID smaller = firstId.compareTo(secondId) < 0 ? firstId : secondId;
		UUID larger = smaller.equals(firstId) ? secondId : firstId;
		UUID bookingId = UUID.randomUUID();
		var one = new InventoryItemRequest();
		one.setTicketCategoryId(smaller);
		one.setQuantity(1);
		var tooMany = new InventoryItemRequest();
		tooMany.setTicketCategoryId(larger);
		tooMany.setQuantity(6);
		var request = new InventoryRequest();
		request.setBookingId(bookingId);
		request.setItems(List.of(one, tooMany));
		try {
			assertThrows(com.ticketbooking.event_service.exception.InsufficientInventoryException.class,
					() -> inventory.reserve(request));
			assertEquals(5, categories.findById(firstId).orElseThrow().getAvailableQuantity());
			assertEquals(5, categories.findById(secondId).orElseThrow().getAvailableQuantity());
			assertEquals(0, db.queryForObject("SELECT count(*) FROM inventory_reservations WHERE booking_id = ?",
					Integer.class, bookingId));
		}
		finally {
			db.update("DELETE FROM inventory_reservations WHERE booking_id = ?", bookingId);
			events.deleteById(event.getId());
		}
	}

	private Event fixture(int count) {
		var event = new Event();
		event.setPublicationStatus("PUBLISHED");
		event.setTitle("Inventory integration test");
		event.setLocation("test");
		event.setEventDate(LocalDateTime.of(2030, 1, 1, 0, 0));
		event.setSalesStartAt(java.time.Instant.now().minusSeconds(60));
		event.setSalesEndAt(java.time.Instant.now().plusSeconds(3600));
		event.setMaxTicketsPerOrder(10);
		var category = new TicketCategory();
		category.setName("test");
		category.setPrice(BigDecimal.TEN);
		category.setTotalQuantity(count);
		category.setAvailableQuantity(count);
		category.setEvent(event);
		event.setTicketCategories(new ArrayList<>(List.of(category)));
		return events.saveAndFlush(event);
	}

	private InventoryRequest request(UUID booking, UUID category, int quantity) {
		var item = new InventoryItemRequest();
		item.setTicketCategoryId(category);
		item.setQuantity(quantity);
		var request = new InventoryRequest();
		request.setBookingId(booking);
		request.setItems(List.of(item));
		return request;
	}

}
