package zw.co.clins.entity;

/**
 * The verdict on one inspection point. ATTENTION and FAIL are what turn an
 * inspection into revenue: they are the items offered back to the customer as a
 * quotation.
 */
public enum InspectionOutcome {
    PASS,
    ATTENTION,
    FAIL,
    NOT_APPLICABLE
}
