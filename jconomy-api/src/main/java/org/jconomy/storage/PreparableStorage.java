package org.jconomy.storage;

/**
 * A repository whose storage must be prepared before JConomy uses it, for example by
 * creating or migrating a database schema.
 * <p>
 * An {@link org.jconomy.accounts.AccountRepository} or
 * {@link org.jconomy.balances.BalanceRepository} may implement this interface. At startup,
 * after config migrations and before
 * {@link org.jconomy.JConomyExtension#onServicesReady}, JConomy calls
 * {@link #prepareStorage()} on each repository it uses that implements it, so a replaced
 * repository's storage is never prepared. An object serving as both repositories is
 * prepared once.
 * </p>
 * <p>
 * Prepare storage here rather than in the repository's constructor. If preparation
 * fails, throw: JConomy then disables itself rather than run against unprepared storage.
 * Two repositories that share one store are each prepared, so preparation must tolerate
 * running twice.
 * </p>
 */
public interface PreparableStorage {

    /**
     * Prepares this repository's storage for use.
     */
    void prepareStorage();
}
