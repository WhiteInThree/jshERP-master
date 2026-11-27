package com.jsh.erp.service;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.jsh.erp.constants.BusinessConstants;
import com.jsh.erp.datasource.entities.*;
import com.jsh.erp.datasource.mappers.DepotHeadMapper;
import com.jsh.erp.datasource.mappers.DepotItemMapperEx;
import com.jsh.erp.datasource.mappers.MaterialCurrentStockMapperEx;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.MockitoJUnitRunner;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@RunWith(MockitoJUnitRunner.Silent.class)
public class DepotItemServiceIssuePriceTest {
    @Spy @InjectMocks private DepotItemService service;
    @Mock private DepotHeadMapper depotHeadMapper;
    @Mock private DepotItemMapperEx depotItemMapperEx;
    @Mock private MaterialCurrentStockMapperEx materialCurrentStockMapperEx;
    @Mock private MaterialService materialService;
    @Mock private MaterialExtendService materialExtendService;
    @Mock private DepotHeadService depotHeadService;
    @Mock private SystemConfigService systemConfigService;
    @Mock private UnitService unitService;

    private DepotHead head;
    private DepotHead apply;

    @Before
    public void setUp() throws Exception {
        head = new DepotHead();
        head.setType(BusinessConstants.DEPOTHEAD_TYPE_OUT);
        head.setSubType(BusinessConstants.SUB_TYPE_OTHER);
        head.setStatus(BusinessConstants.BILLS_STATUS_AUDIT);
        head.setLinkNumber("QGD1");
        when(depotHeadMapper.selectByPrimaryKey(1L)).thenReturn(head);
        apply = new DepotHead();
        apply.setId(2L);
        apply.setType(BusinessConstants.DEPOTHEAD_TYPE_OTHER);
        apply.setSubType(BusinessConstants.SUB_TYPE_PURCHASE_APPLY);
        when(depotHeadService.getDepotHead("QGD1")).thenReturn(apply);

        MaterialExtend extend = new MaterialExtend();
        extend.setId(3L);
        extend.setMaterialId(4L);
        extend.setPurchaseDecimal(new BigDecimal("15"));
        when(materialExtendService.getInfoByBarCode("123")).thenReturn(extend);
        Material material = new Material();
        material.setName("Test material");
        when(materialService.getMaterial(4L)).thenReturn(material);
        Unit unit = new Unit();
        unit.setName("");
        when(materialService.findUnit(4L)).thenReturn(unit);
        when(depotItemMapperEx.getPurchaseUnitPriceByYear(eq(3L), any()))
                .thenReturn(new BigDecimal("3.5"));
        when(materialCurrentStockMapperEx.getCurrentUnitPriceByMId(4L))
                .thenReturn(new BigDecimal("8"));
        when(unitService.parseUnitPriceByUnit(any(), eq(unit), eq("piece")))
                .thenReturn(new BigDecimal("8"));

        doNothing().when(service).deleteOrCancelSerialNumber(anyString(), any(), anyLong());
        doNothing().when(service).deleteDepotItemHeadId(anyLong());
        doNothing().when(service).updateCurrentStock(any());
        doNothing().when(service).updateCurrentUnitPrice(any());
        doNothing().when(service).updateMaterialExtendPrice(anyLong(), anyString(), any(), any());
        doReturn(new BigDecimal("1000")).when(service).getCurrentStockByParam(anyLong(), anyLong());
        doReturn(new BigDecimal("1000")).when(service).getOneBatchNumberStock(anyLong(), anyString(), anyString());
        doReturn(BusinessConstants.BILLS_STATUS_AUDIT).when(service)
                .getBillStatusByParam(any(), anyString(), anyString());
        doNothing().when(service).changeBillStatus(anyString(), anyString());
    }

    @Test
    public void keepsManualPriceAndAmount() throws Exception {
        assertPrice(save("350", null, "add"), "350", "1400", "3.5");
    }

    @Test
    public void keepsExplicitZeroPrice() throws Exception {
        assertPrice(save("0", null, "add"), "0", "0", "3.5");
    }

    @Test
    public void movingAverageOnlyChangesCost() throws Exception {
        when(systemConfigService.getMoveAvgPriceFlag()).thenReturn(true);
        assertPrice(save("7", null, "add"), "7", "28", "8");
    }

    @Test
    public void batchPriceOnlyChangesCost() throws Exception {
        DepotItem batch = new DepotItem();
        batch.setUnitPrice(new BigDecimal("21"));
        doReturn(batch).when(service).getDepotItemByBatchNumber(3L, "B1");
        assertPrice(save("17", "B1", "add"), "17", "68", "21");
    }

    @Test
    public void editingLinkedIssueKeepsPrice() throws Exception {
        assertPrice(save("350", null, "update"), "350", "1400", "3.5");
    }

    @Test
    public void standaloneOtherIssueStillUsesCostPrice() throws Exception {
        head.setLinkNumber(null);
        assertEquals(0, save("350", null, "add").getUnitPrice().compareTo(new BigDecimal("3.5")));
    }

    @Test
    public void nonRequisitionLinkStillUsesCostPrice() throws Exception {
        apply.setSubType(BusinessConstants.SUB_TYPE_PURCHASE_ORDER);
        assertEquals(0, save("350", null, "add").getUnitPrice().compareTo(new BigDecimal("3.5")));
    }

    private DepotItem save(String price, String batchNumber, String actionType) throws Exception {
        JSONObject row = new JSONObject();
        row.put("barCode", "123");
        row.put("unit", "piece");
        row.put("operNumber", new BigDecimal("4"));
        row.put("unitPrice", new BigDecimal(price));
        row.put("allPrice", new BigDecimal(price).multiply(new BigDecimal("4")));
        row.put("depotId", 5L);
        row.put("linkId", 6L);
        row.put("batchNumber", batchNumber);
        JSONArray rows = new JSONArray();
        rows.add(row);
        service.saveDetials(rows.toJSONString(), 1L, actionType, null, null);
        ArgumentCaptor<List> items = ArgumentCaptor.forClass(List.class);
        verify(depotItemMapperEx).batchInsert(items.capture());
        return (DepotItem) items.getValue().get(0);
    }

    private void assertPrice(DepotItem item, String price, String amount, String cost) {
        assertEquals(0, item.getUnitPrice().compareTo(new BigDecimal(price)));
        assertEquals(0, item.getAllPrice().compareTo(new BigDecimal(amount)));
        assertEquals(0, item.getPurchaseUnitPrice().compareTo(new BigDecimal(cost)));
    }
}
