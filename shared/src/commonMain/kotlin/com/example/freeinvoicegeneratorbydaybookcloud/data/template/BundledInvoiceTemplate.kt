package com.example.freeinvoicegeneratorbydaybookcloud.data.template

internal object BundledInvoiceTemplate {
    const val ID = "modern_teal"
    const val BASE_URL = "about:blank"

    val html = """
        <!doctype html>
        <html lang="en">
        <head>
          <meta charset="utf-8">
          <title>Invoice [[invoice_number]]</title>
          <style>
            * { box-sizing: border-box; }
            body { font: 11pt/1.4 Arial, sans-serif; color: #173534; }
            .document { padding: 15mm; }
            header { display: flex; justify-content: space-between; gap: 8mm;
                     align-items: flex-start; border-top: 2mm solid #087f75; padding: 5mm 0; }
            h1 { margin: 0; color: #087f75; font-size: 28pt; line-height: 1.1; }
            h2 { margin: 0 0 2mm; color: #087f75; font-size: 10pt; text-transform: uppercase; }
            p { margin: 0; overflow-wrap: anywhere; }
            .meta { text-align: right; flex: 1; min-width: 0; }
            .number, .name { font-weight: bold; }
            .number { margin: 2mm 0; }
            .logo { display: block; margin: 0 0 3mm; }
            .parties { display: flex; gap: 8mm; margin: 2mm 0 7mm; }
            .party { flex: 1; min-width: 0; border-top: 1px solid #badad5; padding-top: 3mm; }
            .preserve-lines { white-space: pre-wrap; }
            [data-value=""], .optional:empty, .payment:not([data-method="BANK"]):not([data-method="UPI"]),
            .payment:not([data-method="BANK"]) .bank, .payment:not([data-method="UPI"]) .upi,
            [data-visible="false"] { display: none; }
            table { width: 100%; border-collapse: collapse; table-layout: fixed; }
            thead { display: table-header-group; }
            th, td { padding: 2.5mm 2mm; text-align: left; vertical-align: top; }
            th { background: #e5f4f1; color: #115a53; font-size: 10pt; }
            td { border-bottom: 1px solid #d8e6e4; }
            th.number-cell, td.number-cell { text-align: right; }
            small { color: #456762; }
            .summary { width: 72mm; max-width: 100%; margin: 6mm 0 5mm auto; }
            .summary p { display: flex; justify-content: space-between; gap: 6mm; padding: 1.5mm 2mm; }
            .summary p[data-visible="false"] { display: none; }
            .summary .grand-total { background: #e5f4f1; color: #115a53; font-size: 13pt; font-weight: bold; }
            .section { border-top: 1px solid #badad5; padding-top: 3mm; margin-top: 4mm; }
            .parties, header, .summary { break-inside: avoid; page-break-inside: avoid; }
          </style>
        </head>
        <body>
          <main class="document">
            <header>
              <div>
                <img class="logo" src="[[logo_small_src]]" alt="">
                <h1>Invoice</h1>
              </div>
              <div class="meta">
                <p class="number">[[invoice_number]]</p>
                <p>Issued: [[invoice_date]]</p>
                <p data-value="[[due_date]]">Due: [[due_date]]</p>
              </div>
            </header>
            <div class="parties">
              <section class="party">
                <h2>From</h2>
                <p class="name">[[org_name]]</p>
                <p class="optional preserve-lines">[[org_address]]</p>
                <p class="optional">[[org_country]]</p>
                <p class="optional">[[org_email]]</p>
                <p class="optional">[[org_mobile]]</p>
                <p data-value="[[org_gstin]]">GSTIN: [[org_gstin]]</p>
              </section>
              <section class="party">
                <h2>Bill to</h2>
                <p class="name">[[customer_name]]</p>
                <p class="optional preserve-lines">[[customer_address]]</p>
                <p class="optional">[[customer_country]]</p>
                <p class="optional">[[customer_email]]</p>
                <p class="optional">[[customer_mobile]]</p>
                <p data-value="[[customer_gstin]]">GSTIN: [[customer_gstin]]</p>
                <p data-value="[[delivery_state]]">Delivery state: [[delivery_state]]</p>
              </section>
            </div>
            <table aria-label="Invoice items">
              <colgroup><col><col style="width: 12%"><col style="width: 21%"><col style="width: 21%"></colgroup>
              <thead>
                <tr><th>Item</th><th class="number-cell">Qty</th>
                    <th class="number-cell">Unit price</th><th class="number-cell">Amount</th></tr>
              </thead>
              <tbody>
                [[items_start]]
                <tr><td>[[item_name]]</td><td class="number-cell">[[item_quantity]]</td>
                    <td class="number-cell">[[item_price]]</td><td class="number-cell">[[item_total]]</td></tr>
                [[items_end]]
              </tbody>
            </table>
            <div class="summary">
              <p><span>Subtotal</span><span>[[subtotal]]</span></p>
              <p data-visible="[[has_discount]]"><span>Discount</span><span>[[discount]]</span></p>
              <p data-visible="[[has_tax]]"><span>Tax</span><span>[[tax_amount]]</span></p>
              <p data-visible="[[has_roundoff]]"><span>Round off</span><span>[[roundoff]]</span></p>
              <p class="grand-total"><span>Total</span><span>[[grand_total]]</span></p>
            </div>
            <p class="optional">[[amount_in_words]]</p>
            <section class="section payment" data-method="[[payment_method]]">
              <h2>Payment details</h2>
              <p class="bank" data-value="[[account_name]]">Account holder: [[account_name]]</p>
              <p class="bank" data-value="[[account_number]]">Account number: [[account_number]]</p>
              <p class="bank" data-value="[[bank_name]]">Bank: [[bank_name]]</p>
              <p class="upi" data-value="[[upi_id]]">UPI ID: [[upi_id]]</p>
            </section>
            <section class="section" data-value="[[notes]]">
              <h2>Notes</h2><p class="preserve-lines">[[notes]]</p>
            </section>
            <section class="section" data-value="[[terms_and_conditions]]">
              <h2>Terms</h2><p class="preserve-lines">[[terms_and_conditions]]</p>
            </section>
            <section class="section" data-value="[[authority_name]]">
              <p class="name">[[authority_name]]</p><p class="optional">[[authority_designation]]</p>
            </section>
          </main>
        </body>
        </html>
    """.trimIndent()
}
