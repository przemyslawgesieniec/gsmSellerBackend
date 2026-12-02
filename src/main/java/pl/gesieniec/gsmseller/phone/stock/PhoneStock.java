package pl.gesieniec.gsmseller.phone.stock;

import pl.gesieniec.gsmseller.common.OperationNotAllowedException;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import pl.gesieniec.gsmseller.location.LocationEntity;

import java.math.BigDecimal;
import java.util.UUID;
import pl.gesieniec.gsmseller.phone.stock.model.PurchaseType;
import pl.gesieniec.gsmseller.phone.stock.model.Status;
import pl.gesieniec.gsmseller.phone.model.PhoneModels;

@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
@Entity
public class PhoneStock {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private Long id;

    private UUID technicalId;
    private String model;
    private String ram;
    private String memory;
    private String color;
    private String simCardType;
    private String imei;
    private String name;
    private String source;
    private BigDecimal purchasePrice;
    private BigDecimal sellingPrice;
    private LocalDateTime soldAt;
    private LocalDateTime createDateTime;
    private String comment;
    private String description;
    private String batteryCondition;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "phone_model_id")
    private PhoneModels phoneModel;

    @Column(name = "after_service")
    private Boolean afterService;

    @Access(AccessType.FIELD)
    @Column(name = "is_used")
    private boolean used;

    private Boolean isReserved = false;

    private Boolean hasOffer = false;

    @ManyToOne
    @JoinColumn(name = "location_id")
    private LocationEntity location;

    private BigDecimal soldFor;

    @Enumerated(EnumType.STRING)
    @Column(columnDefinition = "varchar(255)")
    private Status status;

    @Enumerated(EnumType.STRING)
    private PurchaseType purchaseType;

    public PhoneStock(UUID technicalId, String model, String ram, String memory, String color, String simCardType, String imei,
                      String name, String source, BigDecimal purchasePrice, BigDecimal sellingPrice,
                      LocationEntity location, Status status, PurchaseType purchaseType, String comment,
        String description,
        String batteryCondition, boolean isUsed) {

        this.technicalId = technicalId;
        this.model = model;
        this.ram = ram;
        this.memory = memory;
        this.color = color;
        this.simCardType = simCardType;
        this.imei = imei;
        this.name = name;
        this.source = source;
        this.purchasePrice = purchasePrice;
        this.sellingPrice = sellingPrice;
        this.location = location;
        this.status = status;
        this.purchaseType = purchaseType;
        this.description = description;
        this.comment = comment;
        this.batteryCondition = batteryCondition;
        this.used = isUsed;
        this.createDateTime = LocalDateTime.now();
    }

    public static PhoneStock create(String model, String ram, String memory, String color, String simCardType, String imei,
                                    String name, String source, BigDecimal purchasePrice, BigDecimal sellingPrice, PurchaseType purchaseType,
                                    String comment, String description, String batteryCondition, boolean isUsed ) {

        return new PhoneStock(UUID.randomUUID(), model, ram, memory, color, simCardType, imei, name,
            source, purchasePrice, sellingPrice, null, Status.WPROWADZONY, purchaseType, comment, description, batteryCondition, isUsed);
    }

    public void update(
        String model,
        String ram,
        String memory,
        String color,
        String simCardType,
        String imei,
        String name,
        String source,
        BigDecimal sellingPrice,
        BigDecimal purchasePrice,
        String description,
        Boolean isUsed,
        String batteryCondition,
        String comment
    ) {
        if (model != null) {
            this.model = model;
        }
        if (ram != null) {
            this.ram = ram;
        }
        if (memory != null) {
            this.memory = memory;
        }
        if (color != null) {
            this.color = color;
        }
        if (simCardType != null) {
            this.simCardType = simCardType;
        }
        if (imei != null) {
            this.imei = imei;
        }
        if (name != null) {
            this.name = name;
        }
        if (source != null) {
            this.source = source;
        }
        if (sellingPrice != null) {
            this.sellingPrice = sellingPrice;
        }
        if (purchasePrice != null) {
            this.purchasePrice = purchasePrice;
        }
        if (description != null) {
            this.description = description;
        }

        if (comment != null) {
            this.comment = comment;
        }

        if (isUsed != null) {
            this.used = isUsed;

            if (!isUsed) {
                this.batteryCondition = null;
            }
            else {
                this.batteryCondition = batteryCondition;
            }
        }


    }

    public void assignPhoneModel(PhoneModels phoneModel) {
        this.phoneModel = phoneModel;
    }


    public void sell(BigDecimal soldPrice, String sellingInfo) {
        if (this.status != Status.DOSTĘPNY) {
            throw new OperationNotAllowedException("Phone cannot be sold in status: " + status);
        }

        this.status = Status.SPRZEDANY;
        this.soldFor = soldPrice;
        this.soldAt = LocalDateTime.now();
        if (sellingInfo != null && !sellingInfo.isBlank()) {
            this.comment = sellingInfo;
        }
    }


    public void returnPhone() {
        this.status = Status.DOSTĘPNY;
        this.soldFor = null;
        this.soldAt = null;
    }

    public void acceptAtLocation(LocationEntity location) {
        this.status = Status.DOSTĘPNY;
        this.location = location;
    }

    public void remove() {
        if (!canBeRemoved()) {
            throw new OperationNotAllowedException(
                "Phone cannot be removed in status: " + this.status
            );
        }

        this.status = Status.USUNIĘTY;
    }

    public void restore() {
        if (this.status != Status.USUNIĘTY && this.status != Status.ODDANY) {
            throw new OperationNotAllowedException("Only deleted or handed-over phones can be restored");
        }

        if (this.status == Status.ODDANY || this.location != null) {
            returnPhone();
        } else {
            this.status = Status.WPROWADZONY;
        }
    }

    public boolean canBeRemoved() {
        return this.status == Status.WPROWADZONY
            || this.status == Status.DOSTĘPNY;
    }

    public void removeFromLocation() {
        if (!canBeRemovedFromLocation()) {
            throw new OperationNotAllowedException(
                "Phone cannot be removed in status: " + this.status
            );
        }
        this.location = null;
        this.status = Status.WPROWADZONY;
    }

    public void moveToLocation(LocationEntity destination) {
        if (this.status != Status.DOSTĘPNY) {
            throw new OperationNotAllowedException("Tylko dostępny telefon można przenieść do innej lokalizacji");
        }
        if (this.location == null) {
            throw new OperationNotAllowedException("Telefon nie jest przypisany do lokalizacji");
        }
        if (this.location == destination || (this.location.getId() != null && this.location.getId().equals(destination.getId()))) {
            throw new OperationNotAllowedException("Telefon już znajduje się w tej lokalizacji");
        }

        this.location = destination;
    }

    public void moveToService() {
        this.status = Status.SERWIS;
    }

    private boolean canBeRemovedFromLocation() {
        return this.status == Status.DOSTĘPNY;
    }

    public void handover(String comment, String price) {
        if (this.status != Status.DOSTĘPNY) {
            throw new OperationNotAllowedException(
                "Phone cannot be handed over in status: " + status
            );
        }
        this.status = Status.ODDANY;
        this.comment = comment;
        this.soldFor = new BigDecimal(price);
        this.sellingPrice = new BigDecimal(price);
        this.soldAt = LocalDateTime.now();
    }

    public boolean isUsed() {
        return used;
    }

    public Boolean isReserved() {
        return isReserved;
    }

    public Boolean isHasOffer() {
        return hasOffer;
    }

    public boolean isAfterService() {
        return Boolean.TRUE.equals(afterService);
    }

    public void setReserved(Boolean reserved) {
        this.isReserved = reserved;
    }

    public void setHasOffer(Boolean hasOffer) {
        this.hasOffer = hasOffer;
    }

    public void markAsAfterService() {
        this.afterService = Boolean.TRUE;
    }

}
