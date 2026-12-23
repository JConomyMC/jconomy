package org.jconomy.commands.admin;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.Duration;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;

import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.incendo.cloud.context.CommandContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.jconomy.accounts.Account;
import org.jconomy.accounts.AccountLocks;
import org.jconomy.accounts.CachedAccountRepositoryFixture;
import org.jconomy.accounts.InMemoryAccountRepository;
import org.jconomy.accounts.LockedAccount;
import org.jconomy.adapters.PlayerResolver;
import org.jconomy.config.YamlConfigFixture;

class AccountCreateCommandHandlerTests {

    private InMemoryAccountRepository accounts;
    private PlayerResolver playerResolver;
    private CommandSender sender;
    private CommandContext<CommandSender> context;
    private AccountLocks accountLocks;
    private AccountCreateCommandHandler handler;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        accounts = new InMemoryAccountRepository();
        playerResolver = mock(PlayerResolver.class);
        sender = mock(CommandSender.class);
        context = mock(CommandContext.class);
        when(context.sender()).thenReturn(sender);
        accountLocks = new AccountLocks(Duration.ofMillis(10));
        handler = new AccountCreateCommandHandler(CachedAccountRepositoryFixture.over(accounts), new AdminArgumentParser(playerResolver, YamlConfigFixture.economyConfig("")),
                accountLocks, new BusyAccountReporter(Logger.getAnonymousLogger()));
    }

    @Test
    void execute_creates_account_and_confirms_to_sender() {
        var playerId = UUID.randomUUID();
        var player = mock(OfflinePlayer.class);
        when(player.getUniqueId()).thenReturn(playerId);
        when(player.getName()).thenReturn("Steve");
        when(playerResolver.resolve("Steve")).thenReturn(player);
        when(context.get("player")).thenReturn("Steve");

        handler.execute(context);

        assertEquals(Optional.of(new Account(playerId, "Steve")), accounts.getAccount(playerId));
        verify(sender).sendMessage(contains("Steve"));
    }

    @Test
    void execute_sends_message_when_account_already_exists() {
        var playerId = UUID.randomUUID();
        var player = mock(OfflinePlayer.class);
        when(player.getUniqueId()).thenReturn(playerId);
        when(player.getName()).thenReturn("Steve");
        when(playerResolver.resolve("Steve")).thenReturn(player);
        when(context.get("player")).thenReturn("Steve");
        accounts.store(new Account(playerId, "Steve"));

        handler.execute(context);

        assertFalse(accounts.upsertCalled);
        verify(sender).sendMessage(anyString());
    }

    @Test
    void execute_sends_error_when_player_unknown() {
        when(context.get("player")).thenReturn("Ghost");
        when(playerResolver.resolve("Ghost")).thenThrow(new NoSuchElementException());

        handler.execute(context);

        verify(sender).sendMessage(anyString());
        assertFalse(accounts.upsertCalled);
    }

    @Test
    void execute_tells_sender_when_account_is_busy() {
        var playerId = UUID.randomUUID();
        var player = mock(OfflinePlayer.class);
        when(player.getUniqueId()).thenReturn(playerId);
        when(playerResolver.resolve("Steve")).thenReturn(player);
        when(context.get("player")).thenReturn("Steve");
        try (var account = LockedAccount.lock(accountLocks, playerId)) {
            handler.execute(context);
        }

        verify(sender).sendMessage("The account for Steve is busy. Try again later.");
        assertFalse(accounts.upsertCalled);
    }
}
