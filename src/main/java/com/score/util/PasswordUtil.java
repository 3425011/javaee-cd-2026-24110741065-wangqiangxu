package com.score.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;

/**
 * 密码哈希工具：加盐 SHA-256。
 *
 * <p>存储格式：{@code sha256$<saltHex>$<hashHex>}，其中
 * hash = SHA-256(saltHex + ":" + 原始密码)。每个用户独立随机盐（16 字节），
 * 同一明文密码在不同用户下的存储值不同，彩虹表无法直接命中。</p>
 *
 * <p>说明：课程设计环境用 JDK 自带的 SHA-256 实现加盐哈希；
 * 生产环境建议改用自适应代价的 bcrypt / Argon2（见安全自查表“后续改进”）。</p>
 */
public final class PasswordUtil {

    private static final String PREFIX = "sha256$";
    private static final int SALT_BYTES = 16;
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordUtil() {
    }

    /** 为明文密码生成随机盐并计算存储串 */
    public static String hash(String rawPassword) {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        String saltHex = toHex(salt);
        return PREFIX + saltHex + "$" + sha256Hex(saltHex + ":" + rawPassword);
    }

    /** 判断存储值是否已是加盐哈希格式 */
    public static boolean isHashed(String stored) {
        return stored != null && stored.startsWith(PREFIX) && stored.split("\\$").length == 3;
    }

    /**
     * 校验明文密码与存储值是否匹配。
     * 已是哈希格式按加盐哈希校验；仍为旧版明文数据时按明文比对（调用方负责升级为哈希）。
     */
    public static boolean matches(String rawPassword, String stored) {
        if (rawPassword == null || stored == null) {
            return false;
        }
        if (!isHashed(stored)) {
            return stored.equals(rawPassword);
        }
        String[] parts = stored.split("\\$");
        String saltHex = parts[1];
        String expected = parts[2];
        String actual = sha256Hex(saltHex + ":" + rawPassword);
        return MessageDigest.isEqual(actual.getBytes(StandardCharsets.UTF_8), expected.getBytes(StandardCharsets.UTF_8));
    }

    private static String sha256Hex(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return toHex(md.digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("当前 JDK 不支持 SHA-256", e);
        }
    }

    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}