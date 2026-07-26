package com.sellm.teaching;

import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class VrPrescriptionRepository {
    private final VrPrescriptionMapper mapper;

    public VrPrescriptionRepository(VrPrescriptionMapper mapper) {
        this.mapper = mapper;
    }

    public VrPrescription save(VrPrescription p) {
        if (p.getId() == null) mapper.insert(p);
        else mapper.update(p);
        return p;
    }

    public VrPrescription findById(Long id) { return mapper.findById(id); }

    public List<VrPrescription> listByOwnerAndChild(Long createdBy, Long childId) {
        return mapper.listByOwnerAndChild(createdBy, childId);
    }

    public int softDelete(Long id, Long createdBy) { return mapper.softDelete(id, createdBy); }
}
