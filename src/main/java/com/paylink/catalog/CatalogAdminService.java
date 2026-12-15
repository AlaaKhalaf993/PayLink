package com.paylink.catalog;

import com.paylink.catalog.CatalogDtos.BillerRequest;
import com.paylink.catalog.CatalogDtos.BillerResponse;
import com.paylink.catalog.CatalogDtos.BillerUpdateRequest;
import com.paylink.catalog.CatalogDtos.FieldRequest;
import com.paylink.catalog.CatalogDtos.ServiceRequest;
import com.paylink.catalog.CatalogDtos.ServiceResponse;
import com.paylink.catalog.CatalogDtos.ServiceUpdateRequest;
import com.paylink.shared.AuditLogService;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Admin operations on the catalog (FR-6). Every change writes an audit record (FR-25). */
@Service
@Transactional
public class CatalogAdminService {

    private static final String BILLER = "BILLER";
    private static final String BILLER_SERVICE = "BILLER_SERVICE";

    private final BillerRepository billers;
    private final BillerServiceRepository services;
    private final BillerRequiredFieldRepository fields;
    private final AuditLogService audit;

    /** Creates the service. */
    public CatalogAdminService(BillerRepository billers, BillerServiceRepository services,
                               BillerRequiredFieldRepository fields, AuditLogService audit) {
        this.billers = billers;
        this.services = services;
        this.fields = fields;
        this.audit = audit;
    }

    /** Adds a new biller. */
    public BillerResponse addBiller(BillerRequest req, UUID actor) {
        if (billers.existsByNameIgnoreCase(req.name())) {
            throw new CatalogConflictException("Biller already exists: " + req.name());
        }
        BillerEntity saved = billers.save(
                new BillerEntity(req.name(), req.category(), req.protocol()));
        audit.record(actor, "CATALOG_BILLER_CREATED", BILLER, saved.getId(), req.reason());
        return BillerResponse.of(saved);
    }

    /** Edits a biller. */
    public BillerResponse editBiller(UUID billerId, BillerUpdateRequest req, UUID actor) {
        BillerEntity biller = requireBiller(billerId);
        biller.setName(req.name());
        biller.setCategory(req.category());
        biller.setProtocol(req.protocol());
        audit.record(actor, "CATALOG_BILLER_UPDATED", BILLER, billerId, req.reason());
        return BillerResponse.of(biller);
    }

    /** Enables or disables a biller. */
    public BillerResponse setBillerActive(UUID billerId, boolean active, String reason,
                                          UUID actor) {
        BillerEntity biller = requireBiller(billerId);
        biller.setActive(active);
        audit.record(actor, active ? "CATALOG_BILLER_ENABLED" : "CATALOG_BILLER_DISABLED",
                BILLER, billerId, reason);
        return BillerResponse.of(biller);
    }

    /** Adds a service under a biller. */
    public ServiceResponse addService(UUID billerId, ServiceRequest req, UUID actor) {
        requireBiller(billerId);
        if (services.existsByBillerIdAndNameIgnoreCase(billerId, req.name())) {
            throw new CatalogConflictException("Service already exists: " + req.name());
        }
        validateRange(req.minAmount(), req.maxAmount());
        BillerServiceEntity saved = services.save(
                new BillerServiceEntity(billerId, req.name(), req.minAmount(), req.maxAmount()));
        audit.record(actor, "CATALOG_SERVICE_CREATED", BILLER_SERVICE, saved.getId(),
                req.reason());
        return ServiceResponse.of(saved, List.of());
    }

    /** Edits a service's name and amount limits. */
    public ServiceResponse editService(UUID serviceId, ServiceUpdateRequest req, UUID actor) {
        BillerServiceEntity service = requireService(serviceId);
        validateRange(req.minAmount(), req.maxAmount());
        service.setName(req.name());
        service.setMinAmount(req.minAmount());
        service.setMaxAmount(req.maxAmount());
        audit.record(actor, "CATALOG_SERVICE_UPDATED", BILLER_SERVICE, serviceId,
                req.reason());
        return ServiceResponse.of(service,
                fields.findByBillerServiceIdOrderByFieldNameAsc(serviceId));
    }

    /** Enables or disables a service. */
    public ServiceResponse setServiceActive(UUID serviceId, boolean active, String reason,
                                            UUID actor) {
        BillerServiceEntity service = requireService(serviceId);
        service.setActive(active);
        audit.record(actor, active ? "CATALOG_SERVICE_ENABLED" : "CATALOG_SERVICE_DISABLED",
                BILLER_SERVICE, serviceId, reason);
        return ServiceResponse.of(service,
                fields.findByBillerServiceIdOrderByFieldNameAsc(serviceId));
    }

    /** Replaces the required input fields of a service. */
    public ServiceResponse replaceRequiredFields(UUID serviceId, List<FieldRequest> requests,
                                                 String reason, UUID actor) {
        BillerServiceEntity service = requireService(serviceId);
        long distinct = requests.stream().map(FieldRequest::name).distinct().count();
        if (distinct != requests.size()) {
            throw new InvalidCatalogDataException("Duplicate field names are not allowed");
        }
        fields.deleteByBillerServiceId(serviceId);
        fields.flush();
        List<BillerRequiredField> created = new ArrayList<>();
        for (FieldRequest r : requests) {
            created.add(new BillerRequiredField(serviceId, r.name(), r.type(), r.required()));
        }
        List<BillerRequiredField> saved = fields.saveAll(created);
        audit.record(actor, "CATALOG_FIELDS_REPLACED", BILLER_SERVICE, serviceId, reason);
        return ServiceResponse.of(service, saved);
    }

    private BillerEntity requireBiller(UUID id) {
        return billers.findById(id)
                .orElseThrow(() -> new CatalogNotFoundException("Biller not found: " + id));
    }

    private BillerServiceEntity requireService(UUID id) {
        return services.findById(id)
                .orElseThrow(() -> new CatalogNotFoundException("Service not found: " + id));
    }

    private static void validateRange(BigDecimal min, BigDecimal max) {
        if (min.compareTo(max) > 0) {
            throw new InvalidCatalogDataException("minAmount must not exceed maxAmount");
        }
    }
}
