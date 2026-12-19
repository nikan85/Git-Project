package service;

import core.*;
import datastructures.BranchTree;

public interface RepositoryStorageInterface {
    boolean isInitialized();

    void initRepository();

    Repository loadRepository();

    Config loadConfig();

    void saveConfig(Config config);

    void saveCommit(Commit commit);

    void saveBranches(BranchTree branches);

    void saveStaging(StagingArea stagingArea);

    void saveHead(Repository repository);

    MergeState loadMergeState();

    void clearStagingFiles();
}
