package org.jconomy.commands.admin;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.NoSuchElementException;
import java.util.UUID;

import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.incendo.cloud.context.CommandContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import org.jconomy.accounts.Account;
import org.jconomy.accounts.AccountDeleter;
import org.jconomy.accounts.AccountLocks;
import org.jconomy.accounts.CachedAccountRepositoryFixture;
import org.jconomy.accounts.InMemoryAccountRepository;
import org.jconomy.balances.BalanceAccess;
import org.jconomy.adapters.PlayerResolver;
import org.jconomy.config.YamlConfigFixture;

class AccountDeleteCommandHandlerTests {

    private InMemoryAccountRepository accounts;
    private BalanceAccess balanceAccess;
    private PlayerResolver playerResolver;
    private CommandSender sender;
    private CommandContext<CommandSender> context;
    private AccountDeleteCommandHandler handler;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        accounts = new InMemoryAccountRepository();
        balanceAccess = mock(BalanceAccess.class);
        playerResolver = mock(PlayerResolver.class);
        sender = mock(CommandSender.class);
        context = mock(CommandContext.class);
        when(context.sender()).thenReturn(sender);
        handler = new AccountDeleteCommandHandler(new AccountDeleter(CachedAccountRepositoryFixture.over(accounts), balanceAccess, new AccountLocks()), new AdminArgumentParser(playerResolver, YamlConfigFixture.economyConfig("")));
    }

    @Test
    void execute_deletes_account_and_balances_and_confirms_to_sender() {
        var playerId = UUID.randomUUID();
        var player = mock(OfflinePlayer.class);
        when(player.getUniqueId()).thenReturn(playerId);
        when(player.getName()).thenReturn("Steve");
        when(playerResolver.resolve("Steve")).thenReturn(player);
        when(context.get("player")).thenReturn("Steve");
        accounts.store(new Account(playerId, "Steve"));

        var durableDeletion = ArgumentCaptor.forClass(Runnable.class);

        handler.execute(context);

        verify(balanceAccess).deleteByAccount(eq(playerId), durableDeletion.capture());
        durableDeletion.getValue().run();
        assertTrue(accounts.getAccount(playerId).isEmpty());
        verify(sender).sendMessage(contains("Steve"));
    }

    @Test
    void execute_sends_error_when_player_unknown() {
        when(context.get("player")).thenReturn("Ghost");
        when(playerResolver.resolve("Ghost")).thenThrow(new NoSuchElementException());

        handler.execute(context);

        verify(sender).sendMessage(anyString());
        assertFalse(accounts.deleteAccountCalled);
        verify(balanceAccess, never()).deleteByAccount(any(), any());
    }
}
