package org.jconomy.balances;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class InMemoryBalanceRepository implements BalanceRepository {
    private final Map<String, BigDecimal> store = new HashMap<>();
    public boolean getCalled = false;
    public boolean failOnAdjustAll = false;
    public Collection<BalanceAssignment> lastAssignAll = null;
    public Collection<BalanceAdjustment> lastAdjustAll = null;
    public Runnable duringAssignAll = () -> {};
    public Runnable duringAdjustAll = () -> {};
    public Runnable duringGet = () -> {};
    public boolean deleteCalled = false;
    public UUID lastDeletedId = null;
    public String lastDeletedWorld = null;
    public String lastDeletedCurrency = null;

    public void store(UUID accountId, String worldName, String currency, BigDecimal amount) {
        store.put(key(accountId, worldName, currency), amount);
    }

    @Override
    public Optional<BigDecimal> get(UUID accountId, String worldName, String currency) {
        getCalled = true;
        duringGet.run();
        return Optional.ofNullable(store.get(key(accountId, worldName, currency)));
    }

    @Override
    public void assignAll(Collection<BalanceAssignment> assignments) {
        lastAssignAll = assignments;
        duringAssignAll.run();
        assignments.forEach(a -> store(a.accountId(), a.worldName(), a.currency(), a.amount()));
    }

    @Override
    public void adjustAll(Collection<BalanceAdjustment> adjustments) {
        if (failOnAdjustAll) throw new RuntimeException("simulated failure");
        lastAdjustAll = adjustments;
        duringAdjustAll.run();
        adjustments.forEach(a ->
                store.merge(key(a.accountId(), a.worldName(), a.currency()), a.delta(), BigDecimal::add));
    }

    @Override
    public void delete(UUID accountId, String worldName, String currency) {
        deleteCalled = true;
        lastDeletedId = accountId;
        lastDeletedWorld = worldName;
        lastDeletedCurrency = currency;
        store.remove(key(accountId, worldName, currency));
    }

    public void removeStoredAccount(UUID accountId) {
        store.keySet().removeIf(k -> k.startsWith(accountId + ":"));
    }

    public Optional<BigDecimal> stored(UUID accountId, String worldName, String currency) {
        return Optional.ofNullable(store.get(key(accountId, worldName, currency)));
    }

    private static String key(UUID id, String world, String currency) {
        return id + ":" + world + ":" + currency;
    }
}
