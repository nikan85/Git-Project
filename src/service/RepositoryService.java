package service;

import core.Config;
import core.Repository;
import exceptions.InvalidUserInfoException;
import exceptions.RepositoryAlreadyInitializedException;
import exceptions.VcsException;

public class RepositoryService {

    private RepositoryStorageInterface storage;

    private Repository repository;
    private Config config;

    public RepositoryService(RepositoryStorageInterface storage) {
        this.storage = storage;
    }

    public void init() {

        if(storage.isInitialized()) {
            throw new RepositoryAlreadyInitializedException();
        }

        storage.initRepository();

        repository = storage.loadRepository();
        config = storage.loadConfig();
    }

    public void openRepository() {

        if(!storage.isInitialized()) {
            throw new RepositoryAlreadyInitializedException();
        }

        repository = storage.loadRepository();
        config = storage.loadConfig();
    }

    public void register(String name, String email) {

        ensureRepositoryLoaded();

        if (name == null || name.trim().isEmpty() || name.trim().contains("@")) {
            throw new InvalidUserInfoException("Invalid user name.");
        }

        if (email == null || email.trim().isEmpty() || !email.trim().contains("@")) {
            throw new InvalidUserInfoException("Invalid email address.");
        }

        config.setUserName(name.trim());
        config.setUserEmail(email.trim());

        storage.saveConfig(config);
    }

    private void ensureRepositoryLoaded() {

        if (repository == null || config == null) {
            openRepository();
        }
    }

    public Repository getRepository() {
        ensureRepositoryLoaded();
        return repository;
    }

    public Config getConfig() {
        ensureRepositoryLoaded();
        return config;
    }

    public boolean isInitialized() {
        return storage.isInitialized();
    }
}
