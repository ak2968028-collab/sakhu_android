import 'dart:typed_data';

import 'package:flutter/services.dart' show rootBundle;
import 'package:pdf/pdf.dart';
import 'package:pdf/widgets.dart' as pw;

import '../data/shop.dart';
import '../models/models.dart';
import 'timber.dart';

class QuotationMeta {
  final String quotationNo;
  final String date;
  final String customerName;
  final String customerPhone;
  final String customerAddress;
  const QuotationMeta({
    required this.quotationNo,
    required this.date,
    required this.customerName,
    required this.customerPhone,
    required this.customerAddress,
  });
}

/// Plain-text quotation used for WhatsApp share & clipboard copy.
String buildQuotationText(List<QuotationItem> items, QuotationMeta m) {
  final total = items.fold<double>(0, (s, i) => s + i.amount);
  final lines = <String>[
    ShopInfo.name,
    'GSTIN: ${ShopInfo.gstin}',
    ShopInfo.address,
    if (m.quotationNo.isNotEmpty) 'Quotation No.: ${m.quotationNo}',
    if (m.date.isNotEmpty) 'Date: ${m.date}',
    if (m.customerName.isNotEmpty) 'Customer: ${m.customerName}',
    if (m.customerPhone.isNotEmpty) 'Phone: ${m.customerPhone}',
    if (m.customerAddress.isNotEmpty) 'Address: ${m.customerAddress}',
    '--------------------------------',
    for (final (i, it) in items.indexed)
      '${i + 1}. ${it.description} | ${it.sizeLine} | Wood section: ${it.sectionLabel} | Qty: ${it.qty} | '
          'Rate: ₹${formatINR(it.unitPrice)} | Amount: ₹${formatINR(it.amount)}',
    '--------------------------------',
    'Grand Total*: ₹ ${formatINR(total)}',
    '',
    'Bank Details:',
    'Account Number - ${BankDetails.accountNumber}',
    'IFSC Code: ${BankDetails.ifscCode}',
    'Name: ${BankDetails.accountName}',
    'Add: ${BankDetails.branchAddress}',
  ];
  return lines.join('\n');
}

pw.Font? _regular;
pw.Font? _bold;

Future<void> _loadFonts() async {
  _regular ??= pw.Font.ttf(await rootBundle.load('assets/fonts/NotoSerif-Regular.ttf'));
  _bold ??= pw.Font.ttf(await rootBundle.load('assets/fonts/NotoSerif-Bold.ttf'));
}

/// Builds the white A4 quotation (same layout as the web "Print View").
Future<Uint8List> buildQuotationPdf(List<QuotationItem> items, QuotationMeta m) async {
  await _loadFonts();
  final total = items.fold<double>(0, (s, i) => s + i.amount);
  final doc = pw.Document(
    title: 'Quotation ${m.quotationNo}'.trim(),
    author: ShopInfo.name,
    theme: pw.ThemeData.withFont(base: _regular!, bold: _bold!),
  );

  const small = pw.TextStyle(fontSize: 9.5);
  final smallBold = pw.TextStyle(fontSize: 9.5, fontWeight: pw.FontWeight.bold);
  const border = pw.BorderSide(color: PdfColors.grey600, width: 0.6);

  pw.Widget underlineField(String label, String value, {double? width}) => pw.Row(
        mainAxisSize: pw.MainAxisSize.min,
        children: [
          pw.Text(label, style: smallBold),
          pw.SizedBox(width: 6),
          pw.Container(
            width: width,
            padding: const pw.EdgeInsets.symmetric(horizontal: 3),
            decoration: const pw.BoxDecoration(border: pw.Border(bottom: pw.BorderSide(width: 0.7))),
            child: pw.Text(value.isEmpty ? ' ' : value, style: small),
          ),
        ],
      );

  pw.Widget cell(String text, {pw.TextAlign align = pw.TextAlign.left, bool bold = false, String? sub}) =>
      pw.Padding(
        padding: const pw.EdgeInsets.symmetric(horizontal: 5, vertical: 6),
        child: pw.Column(
          crossAxisAlignment: switch (align) {
            pw.TextAlign.center => pw.CrossAxisAlignment.center,
            pw.TextAlign.right => pw.CrossAxisAlignment.end,
            _ => pw.CrossAxisAlignment.start,
          },
          children: [
            pw.Text(text, textAlign: align, style: bold ? smallBold : small),
            if (sub != null) pw.Text(sub, style: small),
          ],
        ),
      );

  final layoutRows = <pw.Widget>[];
  for (var i = 0; i < items.length; i += 2) {
    final pair = items.skip(i).take(2).toList();
    layoutRows.add(pw.Padding(
      padding: const pw.EdgeInsets.only(top: 12),
      child: pw.Row(
        crossAxisAlignment: pw.CrossAxisAlignment.start,
        children: [
          for (final it in pair) pw.Expanded(child: _elevation(it)),
          if (pair.length == 1) pw.Expanded(child: pw.SizedBox()),
        ],
      ),
    ));
  }

  doc.addPage(
    pw.MultiPage(
      pageFormat: PdfPageFormat.a4,
      margin: const pw.EdgeInsets.symmetric(horizontal: 15 * PdfPageFormat.mm, vertical: 14 * PdfPageFormat.mm),
      header: (ctx) {
        if (ctx.pageNumber == 1) return pw.SizedBox();
        return pw.Container(
          margin: const pw.EdgeInsets.only(bottom: 12),
          padding: const pw.EdgeInsets.only(bottom: 5),
          decoration: const pw.BoxDecoration(border: pw.Border(bottom: pw.BorderSide(width: 0.8))),
          child: pw.Row(
            mainAxisAlignment: pw.MainAxisAlignment.spaceBetween,
            children: [
              pw.Row(children: [
                pw.Text(ShopInfo.name, style: pw.TextStyle(fontSize: 11, fontWeight: pw.FontWeight.bold)),
                if (m.quotationNo.isNotEmpty) pw.Text('  (Quotation No.: ${m.quotationNo})', style: small),
              ]),
              pw.Text('Page ${ctx.pageNumber} of ${ctx.pagesCount}', style: smallBold),
            ],
          ),
        );
      },
      build: (ctx) => [
        // ---- Shop header ----
        pw.Center(
          child: pw.Column(children: [
            pw.Text(ShopInfo.name,
                style: pw.TextStyle(fontSize: 19, fontWeight: pw.FontWeight.bold, letterSpacing: 0.6)),
            pw.SizedBox(height: 2),
            pw.Text('GSTIN: ${ShopInfo.gstin}', style: smallBold),
            pw.SizedBox(height: 2),
            pw.Text(ShopInfo.address, style: small),
          ]),
        ),
        pw.Divider(thickness: 0.8, height: 20, color: PdfColors.black),

        // ---- Quotation no / date ----
        pw.Align(
          alignment: pw.Alignment.centerRight,
          child: pw.Column(
            crossAxisAlignment: pw.CrossAxisAlignment.end,
            children: [
              underlineField('Quotation No.:', m.quotationNo, width: 110),
              pw.SizedBox(height: 5),
              underlineField('Date:', m.date, width: 110),
            ],
          ),
        ),
        pw.SizedBox(height: 6),
        pw.Text('Quotation Details',
            style: pw.TextStyle(fontSize: 11, fontWeight: pw.FontWeight.bold, decoration: pw.TextDecoration.underline)),
        pw.SizedBox(height: 6),
        underlineField('Customer Name:', m.customerName, width: 290),
        pw.SizedBox(height: 6),
        underlineField('Customer Phone No.:', m.customerPhone, width: 250),
        pw.SizedBox(height: 6),
        underlineField('Address:', m.customerAddress, width: 340),
        pw.SizedBox(height: 14),

        // ---- Items table ----
        pw.Table(
          border: const pw.TableBorder(
            left: border,
            right: border,
            top: border,
            bottom: border,
            horizontalInside: border,
            verticalInside: border,
          ),
          columnWidths: const {
            0: pw.FractionColumnWidth(0.09),
            1: pw.FractionColumnWidth(0.21),
            2: pw.FractionColumnWidth(0.30),
            3: pw.FractionColumnWidth(0.09),
            4: pw.FractionColumnWidth(0.15),
            5: pw.FractionColumnWidth(0.16),
          },
          defaultVerticalAlignment: pw.TableCellVerticalAlignment.middle,
          children: [
            pw.TableRow(
              repeat: true,
              decoration: const pw.BoxDecoration(color: PdfColor.fromInt(0xFFF2F2F2)),
              children: [
                cell('S.No.', align: pw.TextAlign.center, bold: true),
                cell('Description', align: pw.TextAlign.center, bold: true),
                cell('Size / Specification', align: pw.TextAlign.center, bold: true),
                cell('Qty.', align: pw.TextAlign.center, bold: true),
                cell('Rate (₹)', align: pw.TextAlign.center, bold: true),
                cell('Amount (₹)', align: pw.TextAlign.center, bold: true),
              ],
            ),
            for (final (i, it) in items.indexed)
              pw.TableRow(children: [
                cell('${i + 1}', align: pw.TextAlign.center),
                cell(it.description),
                cell(it.sizeLine, sub: 'Wood section: ${it.sectionLabel}'),
                cell('${it.qty}', align: pw.TextAlign.center),
                cell(formatINR(it.unitPrice), align: pw.TextAlign.right),
                cell(formatINR(it.amount), align: pw.TextAlign.right),
              ]),
          ],
        ),
        if (items.isEmpty)
          pw.Container(
            padding: const pw.EdgeInsets.all(18),
            alignment: pw.Alignment.center,
            decoration: const pw.BoxDecoration(
              border: pw.Border(left: border, right: border, bottom: border),
            ),
            child: pw.Text('No items in quotation yet.', style: small.copyWith(color: PdfColors.grey600)),
          ),
        pw.SizedBox(height: 12),
        pw.Align(
          alignment: pw.Alignment.centerRight,
          child: pw.Text('Grand Total*: ₹ ${formatINR(total)}',
              style: pw.TextStyle(fontSize: 11.5, fontWeight: pw.FontWeight.bold)),
        ),

        // ---- Door layout diagrams ----
        if (items.isNotEmpty) ...[
          pw.SizedBox(height: 14),
          pw.Container(
            padding: const pw.EdgeInsets.only(bottom: 3),
            decoration: const pw.BoxDecoration(border: pw.Border(bottom: pw.BorderSide(width: 0.8))),
            child: pw.Text('DOOR SIZE / LAYOUT', style: pw.TextStyle(fontSize: 10, fontWeight: pw.FontWeight.bold)),
          ),
          ...layoutRows,
        ],

        // ---- Bank details ----
        pw.SizedBox(height: 26),
        pw.Text('Bank Details:', style: const pw.TextStyle(fontSize: 13)),
        pw.SizedBox(height: 5),
        pw.Text('Account Number - ${BankDetails.accountNumber}', style: smallBold),
        pw.Text('IFSC Code: ${BankDetails.ifscCode}', style: smallBold),
        pw.Text('Name: ${BankDetails.accountName}', style: smallBold),
        pw.Text('Add: ${BankDetails.branchAddress}', style: smallBold),
      ],
    ),
  );

  return doc.save();
}

pw.Widget _elevation(QuotationItem it) {
  return pw.Column(
    children: [
      pw.Text('DOOR ELEVATION / LAYOUT', style: pw.TextStyle(fontSize: 8.5, fontWeight: pw.FontWeight.bold)),
      pw.Text('${it.sizeLine} | Wood section: ${it.sectionLabel}', style: const pw.TextStyle(fontSize: 7.5)),
      pw.SizedBox(height: 4),
      pw.SizedBox(height: 200, child: pw.SvgImage(svg: elevationSvg(it))),
    ],
  );
}

String _esc(String s) {
  // SVG text uses the built-in PDF fonts: keep to Latin-1 and escape XML.
  final latin = String.fromCharCodes(s.runes.map((r) => r <= 0xFF ? r : 0x3F));
  return latin.replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;');
}

/// Port of FrameElevationSvg.tsx.
String elevationSvg(QuotationItem it) {
  final bars = it.bars ?? const <DrawnWoodBar>[];
  final sb = StringBuffer()
    ..write('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 360 320" width="360" height="320" '
        'font-family="Helvetica">')
    // Height dimension
    ..write('<line x1="48" y1="30" x2="48" y2="265" stroke="#444" stroke-width="0.9"/>')
    ..write('<line x1="43" y1="30" x2="53" y2="30" stroke="#444" stroke-width="0.9"/>')
    ..write('<line x1="43" y1="265" x2="53" y2="265" stroke="#444" stroke-width="0.9"/>')
    ..write('<g transform="translate(36,148) rotate(-90)"><text x="0" y="0" font-size="9" font-weight="bold" '
        'text-anchor="middle" fill="#111">${_esc(it.heightLabel ?? 'HEIGHT')}</text></g>')
    // Width dimension
    ..write('<line x1="80" y1="282" x2="275" y2="282" stroke="#444" stroke-width="0.9"/>')
    ..write('<line x1="80" y1="277" x2="80" y2="287" stroke="#444" stroke-width="0.9"/>')
    ..write('<line x1="275" y1="277" x2="275" y2="287" stroke="#444" stroke-width="0.9"/>')
    ..write('<text x="177" y="295" font-size="9" font-weight="bold" text-anchor="middle" fill="#111">'
        '${_esc(it.widthLabel ?? 'WIDTH')}</text>');

  if (bars.isNotEmpty) {
    sb.write('<g transform="translate(65,18) scale(0.52,0.74)">');
    for (final (i, b) in bars.indexed) {
      final mx = (b.x1 + b.x2) / 2;
      final my = (b.y1 + b.y2) / 2;
      sb
        ..write('<line x1="${b.x1}" y1="${b.y1}" x2="${b.x2}" y2="${b.y2}" stroke="#111111" stroke-width="4" '
            'stroke-linecap="square"/>')
        ..write('<text x="$mx" y="${my - 8}" font-size="15" font-weight="bold" text-anchor="middle" fill="#111">'
            '${_esc("#${i + 1}: ${fmtNum(b.ft)}'-${fmtNum(b.inch)}\"")}</text>');
    }
    sb.write('</g>');
  } else {
    sb
      ..write('<polyline points="80,265 80,30 275,30 275,265" fill="none" stroke="#111111" stroke-width="2.2"/>')
      ..write('<text x="177" y="142" font-size="10" font-weight="bold" text-anchor="middle" fill="#111">'
          '${_esc(it.description.toUpperCase())}</text>')
      ..write('<text x="177" y="156" font-size="9" text-anchor="middle" fill="#333">QTY: ${it.qty} NOS.</text>');
  }

  sb
    ..write('<line x1="275" y1="145" x2="294" y2="145" stroke="#111" stroke-width="0.9"/>')
    ..write('<polygon points="275,145 281,142 281,148" fill="#111"/>')
    ..write('<text x="298" y="141" font-size="8.5" font-weight="bold" fill="#111">WOOD SECTION</text>')
    ..write('<text x="298" y="152" font-size="8.5" fill="#111">${_esc(it.sectionLabel)}</text>')
    ..write('<text x="180" y="311" font-size="8.5" text-anchor="middle" fill="#222">'
        '${_esc('Size: ${it.sizeLine} | Wood section: ${it.sectionLabel} | Quantity: ${it.qty} Nos.')}</text>')
    ..write('</svg>');
  return sb.toString();
}
