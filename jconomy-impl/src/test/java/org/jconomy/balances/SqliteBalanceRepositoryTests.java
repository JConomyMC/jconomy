package org.jconomy.balances;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import org.jconomy.storage.FailingRollbackConnection;
import org.jconomy.storage.SqlConnectionFactory;
import org.jconomy.storage.SqliteMigrator;

class SqliteBalanceRepositoryTests {

    private Connection anchor;
    private SqlConnectionFactory connectionFactory;
    private SqliteBalanceRepository repository;

    @BeforeEach
    void setUp() throws Exception {
        var databaseUrl = "jdbc:sqlite:file:" + UUID.randomUUID() + "?mode=memory&cache=shared";
        connectionFactory = () -> DriverManager.getConnection(databaseUrl);
        anchor = connectionFactory.createConnection();
        new SqliteMigrator(connectionFactory).migrate();
        repository = new SqliteBalanceRepository(connectionFactory);
    }

    @AfterEach
    void tearDown() throws Exception {
        anchor.close();
    }

    // --- get ---

    @Test
    void get_returns_empty_when_no_row_exists() {
        var result = repository.get(UUID.randomUUID(), "world", "gold");

        assertFalse(result.isPresent());
    }

    @Test
    void get_returns_stored_amount() throws Exception {
        var id = UUID.randomUUID();
        insert(id, "world", "gold", BigDecimal.valueOf(150));

        var result = repository.get(id, "world", "gold");

        assertTrue(result.isPresent());
        assertEquals(BigDecimal.valueOf(150), result.get());
    }

    @Test
    void get_returns_empty_for_different_world() throws Exception {
        var id = UUID.randomUUID();
        insert(id, "world", "gold", BigDecimal.valueOf(100));

        var result = repository.get(id, "nether", "gold");

        assertFalse(result.isPresent());
    }

    @Test
    void get_returns_empty_for_different_currency() throws Exception {
        var id = UUID.randomUUID();
        insert(id, "world", "gold", BigDecimal.valueOf(100));

        var result = repository.get(id, "world", "silver");

        assertFalse(result.isPresent());
    }

    // --- assignAll ---

    @Test
    void assignAll_overwrites_existing_amount() throws Exception {
        var id = UUID.randomUUID();
        insert(id, "world", "gold", BigDecimal.valueOf(100));

        repository.assignAll(List.of(new BalanceAssignment(id, "world", "gold", BigDecimal.valueOf(40))));

        assertEquals(0, BigDecimal.valueOf(40).compareTo(repository.get(id, "world", "gold").get()));
    }

    @Test
    void assignAll_inserts_amount_when_no_row_exists() {
        var id = UUID.randomUUID();

        repository.assignAll(List.of(new BalanceAssignment(id, "world", "gold", BigDecimal.valueOf(40))));

        var result = repository.get(id, "world", "gold");
        assertTrue(result.isPresent());
        assertEquals(0, BigDecimal.valueOf(40).compareTo(result.get()));
    }

    @Test
    void assignAll_inserts_new_and_updates_existing_rows_in_one_batch() throws Exception {
        var id = UUID.randomUUID();
        insert(id, "world", "gold", BigDecimal.valueOf(100));

        repository.assignAll(List.of(
                new BalanceAssignment(id, "world", "gold", BigDecimal.valueOf(40)),
                new BalanceAssignment(id, "world", "silver", BigDecimal.valueOf(7))));

        assertEquals(0, BigDecimal.valueOf(40).compareTo(repository.get(id, "world", "gold").get()));
        assertEquals(0, BigDecimal.valueOf(7).compareTo(repository.get(id, "world", "silver").get()));
    }

    static List<String> preciseAmounts() {
        return List.of(
                "0", "1", "-1", "0.1", "0.01", "123.45",
                "0.12345678901234567890123456789",
                "12345678901234567890.123456789",
                "999999999999999999.99",
                "0.00000000000000000001");
    }

    @ParameterizedTest
    @MethodSource("preciseAmounts")
    void assignAll_preserves_amount_precision(String value) {
        var amount = new BigDecimal(value);
        var id = UUID.randomUUID();

        repository.assignAll(List.of(new BalanceAssignment(id, "world", "gold", amount)));

        assertEquals(0, amount.compareTo(repository.get(id, "world", "gold").get()));
    }

    @ParameterizedTest
    @MethodSource("preciseAmounts")
    void assignAll_preserves_amount_precision_within_multi_row_batch(String value) {
        var amount = new BigDecimal(value);
        var id = UUID.randomUUID();

        repository.assignAll(List.of(
                new BalanceAssignment(id, "world", "silver", BigDecimal.ONE),
                new BalanceAssignment(id, "world", "gold", amount)));

        assertEquals(0, amount.compareTo(repository.get(id, "world", "gold").get()));
    }

    @Test
    void assignAll_failure_mid_batch_commits_nothing() throws Exception {
        var existingId = UUID.randomUUID();
        var newId = UUID.randomUUID();
        insert(existingId, "world", "gold", BigDecimal.valueOf(100));
        failInsertsForCurrency("boom");

        assertThrows(RuntimeException.class, () -> repository.assignAll(List.of(
                new BalanceAssignment(existingId, "world", "gold", BigDecimal.valueOf(40)),
                new BalanceAssignment(newId, "world", "gold", BigDecimal.valueOf(25)),
                new BalanceAssignment(newId, "world", "boom", BigDecimal.ONE))));

        assertEquals(0, BigDecimal.valueOf(100).compareTo(repository.get(existingId, "world", "gold").get()));
        assertFalse(repository.get(newId, "world", "gold").isPresent());
    }

    // --- adjustAll ---

    @Test
    void adjustAll_adds_delta_to_existing_amount() throws Exception {
        var id = UUID.randomUUID();
        insert(id, "world", "gold", BigDecimal.valueOf(100));

        repository.adjustAll(List.of(new BalanceAdjustment(id, "world", "gold", BigDecimal.valueOf(10))));

        assertEquals(0, BigDecimal.valueOf(110).compareTo(repository.get(id, "world", "gold").get()));
    }

    @Test
    void adjustAll_inserts_delta_when_no_row_exists() {
        var id = UUID.randomUUID();

        repository.adjustAll(List.of(new BalanceAdjustment(id, "world", "gold", BigDecimal.valueOf(25))));

        var result = repository.get(id, "world", "gold");
        assertTrue(result.isPresent());
        assertEquals(0, BigDecimal.valueOf(25).compareTo(result.get()));
    }

    @ParameterizedTest
    @MethodSource("preciseAmounts")
    void adjustAll_adds_delta_exactly(String value) throws Exception {
        var base = new BigDecimal("0.1");
        var delta = new BigDecimal(value);
        var id = UUID.randomUUID();
        insert(id, "world", "gold", base);

        repository.adjustAll(List.of(new BalanceAdjustment(id, "world", "gold", delta)));

        assertEquals(0, base.add(delta).compareTo(repository.get(id, "world", "gold").get()));
    }

    @Test
    void adjustAll_applies_successive_adjustments_cumulatively() throws Exception {
        var id = UUID.randomUUID();
        insert(id, "world", "gold", BigDecimal.valueOf(100));

        repository.adjustAll(List.of(new BalanceAdjustment(id, "world", "gold", BigDecimal.valueOf(10))));
        repository.adjustAll(List.of(new BalanceAdjustment(id, "world", "gold", BigDecimal.valueOf(20))));

        assertEquals(0, BigDecimal.valueOf(130).compareTo(repository.get(id, "world", "gold").get()));
    }

    @Test
    void adjustAll_failure_mid_batch_commits_nothing() throws Exception {
        var existingId = UUID.randomUUID();
        var newId = UUID.randomUUID();
        insert(existingId, "world", "gold", BigDecimal.valueOf(100));
        failInsertsForCurrency("boom");

        assertThrows(RuntimeException.class, () -> repository.adjustAll(List.of(
                new BalanceAdjustment(existingId, "world", "gold", BigDecimal.valueOf(10)),
                new BalanceAdjustment(newId, "world", "gold", BigDecimal.valueOf(25)),
                new BalanceAdjustment(newId, "world", "boom", BigDecimal.ONE))));

        assertEquals(0, BigDecimal.valueOf(100).compareTo(repository.get(existingId, "world", "gold").get()));
        assertFalse(repository.get(newId, "world", "gold").isPresent());
    }

    @Test
    void adjustAll_reports_batch_failure_when_rollback_also_fails() throws Exception {
        failInsertsForCurrency("boom");
        var failingRollbackRepository = new SqliteBalanceRepository(
                () -> FailingRollbackConnection.wrap(connectionFactory.createConnection()));

        var thrown = assertThrows(RuntimeException.class, () -> failingRollbackRepository.adjustAll(List.of(
                new BalanceAdjustment(UUID.randomUUID(), "world", "boom", BigDecimal.ONE))));

        assertTrue(thrown.getCause().getMessage().contains("boom"));
        assertEquals("rollback failed", thrown.getCause().getSuppressed()[0].getMessage());
    }

    // --- delete ---

    @Test
    void delete_removes_the_matching_row() throws Exception {
        var id = UUID.randomUUID();
        insert(id, "world", "gold", BigDecimal.valueOf(100));

        repository.delete(id, "world", "gold");

        assertFalse(repository.get(id, "world", "gold").isPresent());
    }

    @Test
    void delete_is_a_no_op_when_row_does_not_exist() {
        assertDoesNotThrow(() -> repository.delete(UUID.randomUUID(), "world", "gold"));
    }

    @Test
    void delete_does_not_affect_other_rows() throws Exception {
        var id = UUID.randomUUID();
        insert(id, "world", "gold", BigDecimal.valueOf(100));
        insert(id, "world", "silver", BigDecimal.valueOf(50));

        repository.delete(id, "world", "gold");

        assertTrue(repository.get(id, "world", "silver").isPresent());
    }

    // --- helper ---

    private void insert(UUID id, String world, String currency, BigDecimal amount) throws Exception {
        try (Statement stmt = anchor.createStatement()) {
            stmt.executeUpdate(String.format(
                    "insert into account_balances (account_id, world, currency, amount) values ('%s', '%s', '%s', %s)",
                    id, world, currency, amount.toPlainString()));
        }
    }

    private void failInsertsForCurrency(String currency) throws Exception {
        try (Statement stmt = anchor.createStatement()) {
            stmt.executeUpdate(String.format("""
                    create trigger fail_%1$s before insert on account_balances
                    when new.currency = '%1$s'
                    begin select raise(abort, '%1$s'); end
                    """, currency));
        }
    }

    // --- prepareStorage ---

    @Test
    void prepareStorage_makes_an_unprepared_database_usable() throws Exception {
        SqlConnectionFactory unprepared = unpreparedDatabase();
        try (var keepAlive = unprepared.createConnection()) {
            var unpreparedRepository = new SqliteBalanceRepository(unprepared);
            var id = UUID.randomUUID();

            unpreparedRepository.prepareStorage();
            unpreparedRepository.assignAll(List.of(new BalanceAssignment(id, "world", "gold", BigDecimal.TEN)));

            assertEquals(0, BigDecimal.TEN.compareTo(unpreparedRepository.get(id, "world", "gold").get()));
        }
    }

    @Test
    void prepareStorage_can_run_twice() {
        var id = UUID.randomUUID();
        repository.assignAll(List.of(new BalanceAssignment(id, "world", "gold", BigDecimal.TEN)));

        repository.prepareStorage();
        repository.prepareStorage();

        assertEquals(0, BigDecimal.TEN.compareTo(repository.get(id, "world", "gold").get()));
    }

    private static SqlConnectionFactory unpreparedDatabase() {
        var databaseUrl = "jdbc:sqlite:file:" + UUID.randomUUID() + "?mode=memory&cache=shared";
        return () -> DriverManager.getConnection(databaseUrl);
    }
}
