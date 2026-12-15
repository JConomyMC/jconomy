package org.jconomy.commands.admin;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.NoSuchElementException;

import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.jconomy.adapters.PlayerResolver;
import org.jconomy.config.YamlConfigFixture;

class AdminArgumentParserTests {

    private PlayerResolver playerResolver;
    private CommandSender sender;
    private AdminArgumentParser parser;

    @BeforeEach
    void setUp() {
        playerResolver = mock(PlayerResolver.class);
        sender = mock(CommandSender.class);
        var economyConfig = YamlConfigFixture.economyConfig("""
                currencies:
                  gold:
                    display-name-singular: Gold
                """);
        parser = new AdminArgumentParser(playerResolver, economyConfig);
    }

    @Test
    void resolvePlayer_returns_the_resolved_player() {
        var player = mock(OfflinePlayer.class);
        when(playerResolver.resolve("Steve")).thenReturn(player);

        assertSame(player, parser.resolvePlayer(sender, "Steve"));
        verify(sender, never()).sendMessage(anyString());
    }

    @Test
    void resolvePlayer_reports_an_unknown_player_and_returns_null() {
        when(playerResolver.resolve("Ghost")).thenThrow(new NoSuchElementException());

        assertNull(parser.resolvePlayer(sender, "Ghost"));
        verify(sender).sendMessage("Unknown player: Ghost");
    }

    @Test
    void validateCurrency_accepts_a_configured_currency() {
        assertTrue(parser.validateCurrency(sender, "gold"));
        verify(sender, never()).sendMessage(anyString());
    }

    @Test
    void validateCurrency_reports_an_unknown_currency() {
        assertFalse(parser.validateCurrency(sender, "silver"));
        verify(sender).sendMessage("Unknown currency: silver");
    }

    @Test
    void parseAmount_returns_the_decimal_amount() {
        assertEquals(new BigDecimal("12.50"), parser.parseAmount(sender, "12.50"));
        verify(sender, never()).sendMessage(anyString());
    }

    @Test
    void parseAmount_reports_an_invalid_amount_and_returns_null() {
        assertNull(parser.parseAmount(sender, "lots"));
        verify(sender).sendMessage("Invalid amount: lots");
    }
}
