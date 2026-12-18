// Stable report IDs match the MarkOS Android dashboard, catalog and GST tabs.
export const reportLabels: Record<string, string> = {
  "pos.reports": "Reports",
  "pos.reports.overview": "Overview",
  "pos.reports.overview.hero_summary": "Business performance summary",
  "pos.reports.overview.secondary_metrics": "Gross sales, bills & average bill",
  "pos.reports.overview.sales_target": "Sales target",
  "pos.reports.overview.sales_trend": "Sales trend",
  "pos.reports.overview.money_overview": "Money overview",
  "pos.reports.overview.payment_breakdown": "Payment breakdown",
  "pos.reports.overview.key_reports": "Key reports",
  "pos.reports.insights": "Insights",
  "pos.reports.insights.needs_attention": "Business Alerts",
  "pos.reports.insights.top_products": "Top Products",
  "pos.reports.insights.sales_breakdown": "Sales Breakdown",
  "pos.reports.insights.busiest_hours": "Peak Hours",
  "pos.reports.sales_customers": "Sales & Customers",
  "pos.reports.sales_customers.sales_report": "Sales Report",
  "pos.reports.sales_customers.product_sales": "Product Sales",
  "pos.reports.sales_customers.order_type_report": "Order Type Report",
  "pos.reports.sales_customers.customer_data": "Customer Data Report",
  "pos.reports.sales_customers.credit_report": "Credit Report",
  "pos.reports.finance_accounting": "Finance & Accounting",
  "pos.reports.finance_accounting.profit_and_loss": "Profit & Loss",
  "pos.reports.finance_accounting.balance_sheet": "Balance Sheet",
  "pos.reports.finance_accounting.tax_summary": "Tax Summary",
  "pos.reports.finance_accounting.tax_summary.summary": "GST summary",
  "pos.reports.finance_accounting.tax_summary.gstr_1": "GSTR-1",
  "pos.reports.finance_accounting.tax_summary.gstr_3b": "GSTR-3B",
  "pos.reports.finance_accounting.tax_summary.analytics": "GST analytics",
  "pos.reports.finance_accounting.tax_summary.export": "Export and share",
  "pos.reports.finance_accounting.expenses": "Expenses",
  "pos.reports.finance_accounting.day_book": "Day Book",
  "pos.reports.finance_accounting.cash_flow": "Cash Flow Report",
  "pos.reports.inventory_purchases": "Inventory & Purchases",
  "pos.reports.inventory_purchases.stock_report": "Stock Report",
  "pos.reports.inventory_purchases.purchase_expense": "Purchase Expense",
  "pos.reports.inventory_purchases.stock_movement": "Stock Movement Report",
  "pos.reports.inventory_purchases.supplier_outstanding": "Supplier Outstanding Report",
  "pos.reports.inventory_purchases.warranty_report": "Warranty Report",
  "pos.reports.business_operations": "Business Operations",
  "pos.reports.business_operations.staff_report": "Staff Report",
  "pos.reports.business_operations.returns_refunds": "Returns & Refunds",
  "pos.reports.business_operations.charges_discounts": "Charges & Discounts",
  "pos.reports.business_operations.promotions": "Promotions",
  "pos.reports.business_operations.campaigns_report": "Campaigns Report",
};

type Capabilities = Record<string, boolean | number | string>;
export function resolveReports(plan: Capabilities, overrides: Capabilities = {}) {
  const result: Record<string, { allowed: boolean; reason: string }> = {};
  const policy = { ...plan, ...overrides };
  for (const [key, label] of Object.entries(reportLabels)) {
    const deniedAncestor = Object.entries(policy).find(([scope, allowed]) => allowed === false &&
      (scope === '*' || scope === key || key.startsWith(`${scope}.`) ||
        (scope.endsWith('.*') && key.startsWith(scope.slice(0, -1)))));
    if (deniedAncestor) {
      result[key] = { allowed: false, reason: `Blocked by ${deniedAncestor[0]} policy` };
      continue;
    }
    const parent = result[key.slice(0, key.lastIndexOf('.'))];
    if (parent && !parent.allowed) {
      result[key] = { allowed: false, reason: parent.reason };
      continue;
    }
    const explicit = overrides[key] ?? plan[key];
    const allowed = explicit === undefined
      ? Boolean(parent || plan['pos.*'] === true || plan['*'] === true)
      : explicit === true;
    const source = overrides[key] !== undefined ? 'business override' : 'plan';
    result[key] = { allowed, reason: explicit === undefined && parent ? parent.reason :
      `${allowed ? 'Allowed' : 'Blocked'} by ${label} (${source})` };
  }
  return result;
}
