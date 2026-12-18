package algorithms;

import core.Commit;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public class Hasher {

    public String hashBlob(byte[] content) {
        String header = "blob " + content.length + "\0";

        byte[] headerBytes = header.getBytes(StandardCharsets.UTF_8);
        byte[] data = new byte[headerBytes.length + content.length];

        System.arraycopy(headerBytes, 0, data, 0, headerBytes.length);
        System.arraycopy(content, 0, data, headerBytes.length, content.length);

        return calculateSHA1(data);
    }

    public String hashBlob(String content) {
        return hashBlob(content.getBytes(StandardCharsets.UTF_8));
    }

    public String hashCommit(String parentHash, String[] filePaths, String[] fileHashes, long timestamp, String authorName, String authorEmail, String message) {

        if (filePaths.length != fileHashes.length) {
            throw new IllegalArgumentException("File paths and hashes must have equal lengths.");
        }

        StringBuilder content = new StringBuilder();

        content.append("parent ").append(parentHash == null ? "" : parentHash).append("\n");

        for (int i = 0; i < filePaths.length; i++) {
            content.append(filePaths[i])
                    .append(" ")
                    .append(fileHashes[i])
                    .append("\n");
        }

        content.append("timestamp ").append(timestamp).append("\n");
        content.append("author ").append(authorName).append(" <").append(authorEmail).append(">\n");
        content.append("message ").append(message).append("\n");

        byte[] commitContent = content.toString().getBytes(StandardCharsets.UTF_8);

        String header = "commit " + commitContent.length + "\0";

        byte[] headerBytes = header.getBytes(StandardCharsets.UTF_8);
        byte[] data = new byte[headerBytes.length + commitContent.length];

        System.arraycopy(headerBytes, 0, data, 0, headerBytes.length);
        System.arraycopy(commitContent, 0, data, headerBytes.length, commitContent.length);

        return calculateSHA1(data);
    }

    private String calculateSHA1(byte[] data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");

            byte[] hashBytes = digest.digest(data);

            StringBuilder result = new StringBuilder();

            for(byte b : hashBytes) {
                result.append(String.format("%02x", b & 0xff));
            }

            return result.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-1 algorithm is not available.", e);
        }
    }
}
