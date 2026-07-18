package com.sellm.teaching;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface VrPrescriptionMapper {
    int insert(VrPrescription p);
    VrPrescription findById(@Param("id") Long id);
    List<VrPrescription> listByOwnerAndChild(@Param("createdBy") Long createdBy, @Param("childId") Long childId);
    int update(VrPrescription p);
    int softDelete(@Param("id") Long id, @Param("createdBy") Long createdBy);
}
