package com.sentinelops.order;

import com.sentinelops.order.domain.OrderLineDraft;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

public final class RequestFingerprints {

    private RequestFingerprints() {
    }

    public static String of(String customerId, String currency, List<OrderLineDraft> lines) {
        StringBuilder canonical = new StringBuilder();
        canonical.append(customerId).append('|').append(currency).append('|');
        for (int i = 0; i < lines.size(); i++) {
            OrderLineDraft line = lines.get(i);
            if (i > 0) {
                canonical.append(',');
            }
            canonical.append(line.sku())
                    .append(':')
                    .append(line.quantity())
                    .append(':')
                    .append(line.unitAmount().toPlainString());
        }
        return sha256(canonical.toString());
    }

    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is required", exception);
        }
    }
}
