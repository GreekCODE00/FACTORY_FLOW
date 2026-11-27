package com.example.domain.model

enum class UserRole(val displayName: String, val shortCode: String) {
  OWNER("Owner", "OWN"),
  SALESMAN("Salesman", "SLS"),
  FACTORY_ADMIN("Factory Admin", "ADM"),
  PRODUCTION_SUPERVISOR("Production Supervisor", "PRD"),
  ACCOUNTANT_AUDITOR("Accountant / Auditor", "AUD"),
}

enum class UnitType(val symbol: String, val family: UnitFamily) {
  KG("kg", UnitFamily.MASS),
  G("g", UnitFamily.MASS),
  LITRE("L", UnitFamily.VOLUME),
  ML("ml", UnitFamily.VOLUME),
  PIECE("pcs", UnitFamily.DISCRETE),
  PACKET("pkt", UnitFamily.PACKAGED),
  CARTON("ctn", UnitFamily.PACKAGED),
}

enum class UnitFamily {
  MASS,
  VOLUME,
  DISCRETE,
  PACKAGED,
}

enum class InventoryCategory(val label: String) {
  RAW_MATERIAL("Raw Material"),
  PACKAGING("Packaging"),
  FINISHED_GOOD("Finished Good"),
}

enum class OrderStatus(val label: String) {
  SUBMITTED("Submitted"),
  APPROVED("Approved"),
  REJECTED("Rejected"),
  INVOICED("Invoiced"),
  PARTIALLY_DISPATCHED("Partially Dispatched"),
  DISPATCHED("Dispatched"),
}

enum class ProductionStatus(val label: String) {
  IN_PROGRESS("In Progress"),
  OUTPUT_RECORDED("Output Recorded"),
  COMPLETED("Completed"),
}

enum class InvoiceStatus(val label: String) {
  POSTED("Posted"),
  CANCELLED_BY_CN("Cancelled (Credit Note)"),
}

enum class DocumentType(val label: String) {
  OPENING_BALANCE("Opening Balance"),
  PURCHASE("Purchase Receipt"),
  PRODUCTION_ISSUE("Production Issue"),
  PRODUCTION_OUTPUT("Production Output"),
  DISPATCH("Sales Dispatch"),
  ADJUSTMENT("Audit Adjustment"),
}

enum class ReportType(val title: String, val category: String) {
  SALES_REGISTER("Sales Register", "Sales & GST"),
  CUSTOMER_WISE_SALES("Customer-wise Sales", "Sales & GST"),
  PRODUCT_WISE_SALES("Product-wise Sales", "Sales & GST"),
  GST_OUTWARD_SUMMARY("GST Outward-Supply Summary", "Sales & GST"),
  PURCHASE_REGISTER("Purchase Register", "Procurement & Stock"),
  RAW_MATERIAL_SUMMARY("Raw-Material Stock Summary", "Procurement & Stock"),
  PACKAGING_STOCK_SUMMARY("Packaging Stock Summary", "Procurement & Stock"),
  FINISHED_GOODS_SUMMARY("Finished-Goods Stock Summary", "Procurement & Stock"),
  COMPLETE_STOCK_LEDGER("Complete Stock Ledger", "Procurement & Stock"),
  PRODUCTION_CONSUMPTION("Production Planned vs Actual", "Production & Costing"),
  YIELD_AND_WASTAGE("Yield & Wastage Report", "Production & Costing"),
  PAYMENTS_REGISTER("Payments Register", "Receivables"),
  CUSTOMER_OUTSTANDING("Customer Outstanding", "Receivables"),
  RECEIVABLES_AGEING("Receivables Ageing", "Receivables"),
}
