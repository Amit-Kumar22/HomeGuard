package com.homeguard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
class SchemaTests {

	@Autowired
	JdbcTemplate jdbc;

	@Test
	void seedsBuiltInTemplatesAndChecklists() {
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM activity_templates WHERE household_id IS NULL",
				Integer.class))
			.isEqualTo(8);
		assertThat(jdbc.queryForList("""
				SELECT CONCAT(c.type, ':', COUNT(*)) FROM checklists c JOIN checklist_items i ON i.checklist_id = c.id
				WHERE c.household_id IS NULL AND i.household_id IS NULL GROUP BY c.type""", String.class))
			.containsExactlyInAnyOrder("NIGHT:11", "LEAVING:10", "VACATION:8");
	}

	@Test
	void databaseSessionUsesUtc() {
		assertThat(jdbc.queryForObject("SELECT TIMESTAMPDIFF(SECOND, UTC_TIMESTAMP(), NOW())", Integer.class)).isZero();
	}

	@Test
	void rejectsUserWithoutEmailOrMobile() {
		assertThatThrownBy(() -> jdbc.update("""
				INSERT INTO users (name, password_hash, created_at, updated_at)
				VALUES ('x', 'x', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6))""")).isInstanceOf(DataAccessException.class)
			.hasMessageContaining("ck_users_contact");
	}

}
