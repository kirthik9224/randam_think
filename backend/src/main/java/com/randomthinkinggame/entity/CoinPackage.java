package com.randomthinkinggame.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "coin_packages", uniqueConstraints = {
    @UniqueConstraint(name = "uk_pkg_code", columnNames = "package_code")
})
public class CoinPackage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "package_code", nullable = false, unique = true, length = 40)
    private String packageCode;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(name = "price_in_paise", nullable = false)
    private long priceInPaise;

    @Column(name = "coin_amount", nullable = false)
    private long coinAmount;

    @Column(nullable = false, length = 10)
    private String currency = "INR";

    @Column(nullable = false)
    private boolean active = true;

    public CoinPackage() {}

    public CoinPackage(String packageCode, String name, long priceInPaise, long coinAmount) {
        this.packageCode = packageCode;
        this.name = name;
        this.priceInPaise = priceInPaise;
        this.coinAmount = coinAmount;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getPackageCode() { return packageCode; }
    public void setPackageCode(String packageCode) { this.packageCode = packageCode; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public long getPriceInPaise() { return priceInPaise; }
    public void setPriceInPaise(long priceInPaise) { this.priceInPaise = priceInPaise; }

    public long getCoinAmount() { return coinAmount; }
    public void setCoinAmount(long coinAmount) { this.coinAmount = coinAmount; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
