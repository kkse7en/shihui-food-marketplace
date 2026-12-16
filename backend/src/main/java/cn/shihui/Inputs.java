package cn.shihui;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;

record Credentials(
    @NotBlank @Pattern(regexp = "[a-zA-Z0-9_]{3,32}") String username,
    @NotBlank @Size(min = 8, max = 72) String password,
    @Pattern(regexp = "CUSTOMER|MERCHANT|ADMIN") String role) {}

record Registration(
    @NotBlank @Pattern(regexp = "[a-zA-Z0-9_]{3,32}") String username,
    @NotBlank @Size(min = 8, max = 72) String password,
    @NotBlank @Size(max = 40) String displayName,
    @Pattern(regexp = "CUSTOMER|MERCHANT") String role) {}

record ReviewLinkInput(@NotBlank @Pattern(regexp = "[a-f0-9]{64}") String token) {}

record ProfileInput(
    @NotBlank @Pattern(regexp = "[a-zA-Z0-9_]{3,32}") String username,
    @NotBlank @Size(max = 40) String displayName,
    @Size(max = 72) String currentPassword,
    @Size(min = 8, max = 72) String newPassword,
    @Size(max = 40000) String avatar) {}

record CategoryInput(
    @NotBlank @Size(max = 18) String name, @NotBlank @Size(max = 60) String description) {}

record ApplicationInput(
    @NotBlank @Size(max = 40) String shopName,
    @NotBlank @Size(max = 20) String contactName,
    @NotBlank @Pattern(regexp = "[+]?[0-9 ]{7,20}") String phone,
    @NotBlank @Size(max = 64) String categoryId,
    @NotBlank @Size(max = 120) String address) {}

record ReviewInput(
    @NotNull @Min(1) Integer revision,
    @Pattern(regexp = "approved|revision") @NotBlank String status,
    @NotBlank @Size(max = 200) String note) {}

record OfferInput(
    @NotBlank @Size(max = 60) String name,
    @NotBlank @Size(max = 64) String categoryId,
    @NotBlank @Size(max = 500) String description,
    @NotBlank @Size(max = 30) String unit,
    @NotNull @DecimalMin("0.01") @DecimalMax("999999.99") @Digits(integer = 6, fraction = 2)
        BigDecimal price,
    @NotNull @DecimalMin("0.01") @DecimalMax("999999.99") @Digits(integer = 6, fraction = 2)
        BigDecimal originalPrice,
    @NotNull @Min(0) @Max(100000) Integer stock,
    @NotBlank @Pattern(regexp = "[0-9]{4}-[0-9]{2}-[0-9]{2}") String pickupDate,
    @NotBlank @Pattern(regexp = "[0-9]{2}:[0-9]{2}") String pickupStart,
    @NotBlank @Pattern(regexp = "[0-9]{2}:[0-9]{2}") String pickupEnd,
    @Size(max = 1000) String image,
    @Pattern(regexp = "active|hidden|draft") String status,
    @Min(0) Long version) {}

record ExpectedOffer(
    @NotBlank @Size(max = 60) String name,
    @NotBlank @Size(max = 30) String unit,
    @NotBlank @Size(max = 10) String pickupDate,
    @NotBlank @Size(max = 5) String pickupStart,
    @NotBlank @Size(max = 5) String pickupEnd) {}

record OrderLineInput(
    @NotBlank @Size(max = 40) String offerId,
    @NotNull @Min(1) @Max(100000) Integer quantity,
    @DecimalMin("0.01") @DecimalMax("999999.99") @Digits(integer = 6, fraction = 2)
        BigDecimal expectedPrice,
    @Valid ExpectedOffer expectedOffer) {
  OrderLineInput(String offerId, Integer quantity, BigDecimal price) {
    this(offerId, quantity, price, null);
  }

  OrderLineInput(String offerId, Integer quantity) {
    this(offerId, quantity, null);
  }
}

record OrderInput(
    @NotEmpty @Size(max = 30) List<@NotNull @Valid OrderLineInput> lines,
    @NotBlank @Pattern(regexp = "[a-zA-Z0-9-]{16,80}") String requestKey) {}

record StatusInput(@NotBlank @Pattern(regexp = "ready|cancelled|rejected|expired") String status) {}

record VerifyInput(@NotBlank @Pattern(regexp = "[0-9]{6}") String code) {}
