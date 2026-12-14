package org.jconomy.listeners;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.jconomy.balances.BalanceAccess;
import org.jconomy.config.CacheConfig;
import org.jconomy.config.YamlConfigFixture;
import org.jconomy.config.economy.EconomyConfig;

class PlayerJoinListenerTests {

    private static final String GOLD_WARMS_ON_JOIN = """
            gold:
              cache:
                warm-on-join: true
            """;

    private static final String GOLD_WARMS_ON_TELEPORT = """
            gold:
              cache:
                warm-on-teleport: true
            """;

    private JavaPlugin plugin;
    private BalanceAccess balanceAccess;
    private CacheConfig cacheConfig;
    private BukkitScheduler scheduler;

    @BeforeEach
    void setUp() {
        plugin = mock(JavaPlugin.class);
        balanceAccess = mock(BalanceAccess.class);
        cacheConfig = mock(CacheConfig.class);
        scheduler = mock(BukkitScheduler.class);
    }

    @Test
    void cacheDefaultWorldBalance_does_not_warm_when_global_toggle_disabled() {
        var listener = listenerWithCurrencies(GOLD_WARMS_ON_JOIN);
        var event = new PlayerJoinEvent(playerInWorld(UUID.randomUUID(), "world"), "");
        when(cacheConfig.isWarmOnJoinEnabled()).thenReturn(false);

        listener.cacheDefaultWorldBalance(event);

        verifyNoInteractions(scheduler);
        verifyNoInteractions(balanceAccess);
    }

    @Test
    void cacheDefaultWorldBalance_warms_only_currencies_enabled_for_join() {
        var listener = listenerWithCurrencies("""
                gold:
                  cache:
                    warm-on-join: true
                tokens:
                  cache:
                    warm-on-join: false
                """);
        var playerId = UUID.randomUUID();
        var event = new PlayerJoinEvent(playerInWorld(playerId, "world"), "");
        when(cacheConfig.isWarmOnJoinEnabled()).thenReturn(true);
        when(balanceAccess.get(playerId, "world", "gold")).thenReturn(Optional.of(BigDecimal.ONE));
        runScheduledTasksImmediately();

        listener.cacheDefaultWorldBalance(event);

        verify(scheduler, times(1)).runTaskAsynchronously(eq(plugin), any(Runnable.class));
        verify(balanceAccess).get(playerId, "world", "gold");
        verify(balanceAccess, never()).get(playerId, "world", "tokens");
    }

    @Test
    void cacheDefaultWorldBalance_warms_default_and_joined_world_for_enabled_currency() {
        var listener = listenerWithCurrencies(GOLD_WARMS_ON_JOIN);
        var playerId = UUID.randomUUID();
        var event = new PlayerJoinEvent(playerInWorld(playerId, "nether"), "");
        when(cacheConfig.isWarmOnJoinEnabled()).thenReturn(true);
        when(balanceAccess.get(playerId, "world", "gold")).thenReturn(Optional.of(BigDecimal.ONE));
        when(balanceAccess.get(playerId, "nether", "gold")).thenReturn(Optional.of(BigDecimal.ONE));
        runScheduledTasksImmediately();

        listener.cacheDefaultWorldBalance(event);

        verify(scheduler, times(2)).runTaskAsynchronously(eq(plugin), any(Runnable.class));
        verify(balanceAccess).get(playerId, "world", "gold");
        verify(balanceAccess).get(playerId, "nether", "gold");
    }

    @Test
    void cacheDefaultWorldBalance_schedules_async_task_via_injected_scheduler() {
        var listener = listenerWithCurrencies(GOLD_WARMS_ON_JOIN);
        var event = new PlayerJoinEvent(playerInWorld(UUID.randomUUID(), "world"), "");
        when(cacheConfig.isWarmOnJoinEnabled()).thenReturn(true);

        listener.cacheDefaultWorldBalance(event);

        verify(scheduler).runTaskAsynchronously(eq(plugin), any(Runnable.class));
    }

    @Test
    void cacheJoinedWorldBalance_does_not_warm_for_same_world_teleport() {
        var listener = listenerWithCurrencies(GOLD_WARMS_ON_TELEPORT);
        var event = teleport(playerInWorld(UUID.randomUUID(), "world"), "world", "world");
        when(cacheConfig.isWarmOnTeleportEnabled()).thenReturn(true);

        listener.cacheJoinedWorldBalance(event);

        verifyNoInteractions(scheduler);
        verifyNoInteractions(balanceAccess);
    }

    @Test
    void cacheJoinedWorldBalance_warms_for_cross_world_teleport() {
        var listener = listenerWithCurrencies(GOLD_WARMS_ON_TELEPORT);
        var playerId = UUID.randomUUID();
        var event = teleport(playerInWorld(playerId, "world"), "world", "nether");
        when(cacheConfig.isWarmOnTeleportEnabled()).thenReturn(true);
        when(balanceAccess.get(playerId, "nether", "gold")).thenReturn(Optional.of(BigDecimal.ONE));
        runScheduledTasksImmediately();

        listener.cacheJoinedWorldBalance(event);

        verify(scheduler).runTaskAsynchronously(eq(plugin), any(Runnable.class));
        verify(balanceAccess).get(playerId, "nether", "gold");
    }

    @Test
    void cacheDefaultWorldBalance_continues_when_balance_resolution_fails_for_one_currency() {
        var listener = listenerWithCurrencies("""
                gold:
                  cache:
                    warm-on-join: true
                tokens:
                  cache:
                    warm-on-join: true
                """);
        var playerId = UUID.randomUUID();
        var event = new PlayerJoinEvent(playerInWorld(playerId, "world"), "");
        when(cacheConfig.isWarmOnJoinEnabled()).thenReturn(true);
        when(balanceAccess.get(playerId, "world", "gold")).thenThrow(new RuntimeException("balance resolution failure"));
        when(balanceAccess.get(playerId, "world", "tokens")).thenReturn(Optional.of(BigDecimal.ONE));
        runScheduledTasksImmediately();

        assertDoesNotThrow(() -> listener.cacheDefaultWorldBalance(event));

        verify(scheduler, times(2)).runTaskAsynchronously(eq(plugin), any(Runnable.class));
        verify(balanceAccess).get(playerId, "world", "gold");
        verify(balanceAccess).get(playerId, "world", "tokens");
    }

    // --- Helpers ---

    private PlayerJoinListener listenerWithCurrencies(String currenciesYaml) {
        EconomyConfig config = YamlConfigFixture.economyConfig("""
                default-currency: gold
                default-world-name: world
                currencies:
                %s""".formatted(currenciesYaml.indent(2)));
        return new PlayerJoinListener(plugin, balanceAccess, cacheConfig, config, scheduler);
    }

    private void runScheduledTasksImmediately() {
        doAnswer(invocation -> {
            Runnable task = invocation.getArgument(1);
            task.run();
            return null;
        }).when(scheduler).runTaskAsynchronously(eq(plugin), any(Runnable.class));
    }

    private static PlayerTeleportEvent teleport(Player player, String fromWorld, String toWorld) {
        var from = locationInWorld(fromWorld);
        var to = locationInWorld(toWorld);
        var event = mock(PlayerTeleportEvent.class);
        when(event.getPlayer()).thenReturn(player);
        when(event.getFrom()).thenReturn(from);
        when(event.getTo()).thenReturn(to);
        return event;
    }

    private static Player playerInWorld(UUID id, String worldName) {
        var location = locationInWorld(worldName);
        var player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(id);
        when(player.getLocation()).thenReturn(location);
        return player;
    }

    private static Location locationInWorld(String worldName) {
        var world = mock(World.class);
        when(world.getName()).thenReturn(worldName);
        var location = mock(Location.class);
        when(location.getWorld()).thenReturn(world);
        return location;
    }
}
