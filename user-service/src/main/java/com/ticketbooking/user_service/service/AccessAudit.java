package com.ticketbooking.user_service.service;

import com.ticketbooking.user_service.entity.User;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class AccessAudit {

	private final JdbcTemplate db;

	public AccessAudit(JdbcTemplate db) {
		this.db = db;
	}

	public void record(UUID actor, User user, String oldRole, Boolean oldLocked) {
		db.update(
				"INSERT INTO access_audit(actor,target,previous_role,new_role,previous_locked,new_locked) VALUES (?,?,?,?,?,?)",
				actor, user.getId(), oldRole, user.getRole(), oldLocked, user.isLocked());
	}

	public List<Map<String, Object>> history(UUID target) {
		return db.queryForList(
				"SELECT id,actor,target,previous_role,new_role,previous_locked,new_locked,changed_at FROM access_audit WHERE target=? ORDER BY id DESC",
				target);
	}

}
