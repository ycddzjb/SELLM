package com.sellm.teaching;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface VrSessionMapper {
    int insert(VrSessionRecord s);
    List<VrSessionRecord> listByPrescription(@Param("prescriptionId") Long prescriptionId);
}
