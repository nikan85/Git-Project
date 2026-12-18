package core;

import datastructures.MyArrayList;

public class MergeState {
    private String sourceBranch;
    private String targetBranch;

    private String sourceCommitId;
    private String targetCommitId;

    private MyArrayList<Conflict> conflicts;

    public MergeState(String sourceBranch, String targetBranch, String sourceCommitId, String targetCommitId) {
        this.sourceBranch = sourceBranch;
        this.targetBranch = targetBranch;
        this.sourceCommitId = sourceCommitId;
        this.targetCommitId = targetCommitId;

        this.conflicts = new MyArrayList<>();
    }

    public String getSourceBranch() {
        return sourceBranch;
    }

    public String getTargetBranch() {
        return targetBranch;
    }

    public String getSourceCommitId() {
        return sourceCommitId;
    }

    public String getTargetCommitId() {
        return targetCommitId;
    }

    public MyArrayList<Conflict> getConflicts() {
        return conflicts;
    }

    public void addConflict(Conflict conflict) {
        conflicts.add(conflict);
    }

    public Conflict getConflict(String filePath) {
        for (int i = 0; i < conflicts.size(); i++) {
            Conflict conflict = conflicts.get(i);

            if (conflict.getFilePath().equals(filePath)) {
                return conflict;
            }
        }

        return null;
    }

    public boolean hasConflict(String filePath) {
        return getConflict(filePath) != null;
    }

    public boolean hasUnresolvedConflicts() {
        for (int i = 0; i < conflicts.size(); i++) {
            if (!conflicts.get(i).isResolved()) {
                return true;
            }
        }

        return false;
    }

    public boolean areAllConflictsResolved() {
        return !hasUnresolvedConflicts();
    }

    public int getConflictCount() {
        return conflicts.size();
    }
}
