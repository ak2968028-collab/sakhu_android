import 'dart:math' as math;

import 'package:material_ui/material_ui.dart';
import 'package:flutter/services.dart';
import 'package:pdf/pdf.dart';
import 'package:printing/printing.dart';
import 'package:provider/provider.dart';
import 'package:url_launcher/url_launcher.dart';

import '../models/models.dart';
import '../services/quotation_pdf.dart';
import '../services/timber.dart';
import '../state/app_state.dart';
import '../theme.dart';
import '../widgets/common.dart';

class QuotationScreen extends StatefulWidget {
  const QuotationScreen({super.key});

  @override
  State<QuotationScreen> createState() => _QuotationScreenState();
}

class _QuotationScreenState extends State<QuotationScreen> {
  bool _showQuickRow = false;
  final _quickDesc = TextEditingController(text: 'Wooden Door');
  final _quickSize = TextEditingController(text: "7'-0\" × 3'-6\"");
  final _quickSection = TextEditingController(text: '5" × 3"');
  final _quickQty = TextEditingController(text: '1');
  final _quickRate = TextEditingController(text: '8203');

  @override
  void dispose() {
    for (final c in [_quickDesc, _quickSize, _quickSection, _quickQty, _quickRate]) {
      c.dispose();
    }
    super.dispose();
  }

  QuotationMeta _meta(AppState s) => QuotationMeta(
        quotationNo: s.quotationNo,
        date: s.quotationDate,
        customerName: s.customerName,
        customerPhone: s.customerPhone,
        customerAddress: s.customerAddress,
      );

  String _fileName(AppState s) {
    final no = s.quotationNo.trim().replaceAll(RegExp(r'[^A-Za-z0-9_-]+'), '_');
    return no.isEmpty ? 'Sakhu_Quotation.pdf' : 'Sakhu_Quotation_$no.pdf';
  }

  void _addQuickRow(AppState s) {
    final rate = double.tryParse(_quickRate.text) ?? 0;
    if (_quickDesc.text.trim().isEmpty || rate <= 0) {
      showToast(context, 'Enter a description and a rate');
      return;
    }
    s.addQuotationItem(QuotationItem(
      description: _quickDesc.text.trim(),
      sizeLine: _quickSize.text.trim().isEmpty ? 'Custom Size' : _quickSize.text.trim(),
      sectionLabel: _quickSection.text.trim().isEmpty ? '5" × 3"' : _quickSection.text.trim(),
      qty: math.max(1, int.tryParse(_quickQty.text) ?? 1),
      unitPrice: rate,
    ));
    setState(() => _showQuickRow = false);
    FocusScope.of(context).unfocus();
  }

  Future<void> _whatsApp(AppState s) async {
    final text = Uri.encodeComponent(buildQuotationText(s.combinedItems, _meta(s)));
    final ok = await launchUrl(Uri.parse('https://wa.me/?text=$text'), mode: LaunchMode.externalApplication);
    if (!ok && mounted) showToast(context, 'Could not open WhatsApp');
  }

  Future<void> _copy(AppState s) async {
    await Clipboard.setData(ClipboardData(text: buildQuotationText(s.combinedItems, _meta(s))));
    if (mounted) showToast(context, 'Quotation copied');
  }

  Future<void> _print(AppState s) async {
    final items = s.combinedItems;
    final meta = _meta(s);
    await Printing.layoutPdf(name: _fileName(s), onLayout: (_) => buildQuotationPdf(items, meta));
  }

  Future<void> _sharePdf(AppState s) async {
    final bytes = await buildQuotationPdf(s.combinedItems, _meta(s));
    await Printing.sharePdf(bytes: bytes, filename: _fileName(s));
  }

  void _openPreview(AppState s) {
    final items = s.combinedItems;
    final meta = _meta(s);
    final name = _fileName(s);
    Navigator.of(context).push(MaterialPageRoute(
      builder: (_) => Scaffold(
        appBar: AppBar(
          title: const Text('A4 Print View', style: TextStyle(fontWeight: FontWeight.w800)),
          shape: const Border(bottom: BorderSide(color: AppColors.border)),
        ),
        body: PdfPreview(
          build: (_) => buildQuotationPdf(items, meta),
          pdfFileName: name,
          initialPageFormat: PdfPageFormat.a4,
          canChangePageFormat: false,
          canChangeOrientation: false,
          canDebug: false,
          allowPrinting: true,
          allowSharing: true,
        ),
      ),
    ));
  }

  @override
  Widget build(BuildContext context) {
    final s = context.watch<AppState>();
    final items = s.combinedItems;
    final empty = items.isEmpty;

    return ListView(
      padding: const EdgeInsets.fromLTRB(12, 14, 12, 24),
      keyboardDismissBehavior: ScrollViewKeyboardDismissBehavior.onDrag,
      children: [
        // ---- Toolbar ----
        AppCard(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Row(
                children: [
                  Container(
                    width: 40,
                    height: 40,
                    decoration: BoxDecoration(color: AppColors.warm, borderRadius: BorderRadius.circular(12)),
                    child: const Icon(Icons.request_quote, color: AppColors.woodDark),
                  ),
                  const SizedBox(width: 10),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          'Quotation (${items.length} ${items.length == 1 ? 'Item' : 'Items'})',
                          style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w900, color: AppColors.woodDark),
                        ),
                        Text.rich(TextSpan(
                          text: 'Grand Total: ',
                          style: const TextStyle(fontSize: 12.5, color: AppColors.muted),
                          children: [
                            TextSpan(
                              text: '₹${formatINR(s.grandTotal)}',
                              style: const TextStyle(fontWeight: FontWeight.w900, color: AppColors.woodDark),
                            ),
                          ],
                        )),
                      ],
                    ),
                  ),
                ],
              ),
              const SizedBox(height: 12),
              GridView.count(
                crossAxisCount: 2,
                shrinkWrap: true,
                physics: const NeverScrollableScrollPhysics(),
                mainAxisSpacing: 8,
                crossAxisSpacing: 8,
                childAspectRatio: 3.6,
                children: [
                  PillButton(label: 'Draw Frame', icon: Icons.edit, onPressed: () => s.goTo(Tabs.draw)),
                  PillButton(
                    label: 'Add Row',
                    icon: Icons.add,
                    background: Colors.white,
                    foreground: AppColors.woodDark,
                    borderColor: AppColors.border,
                    onPressed: () => setState(() => _showQuickRow = !_showQuickRow),
                  ),
                  PillButton(
                    label: 'A4 Preview',
                    icon: Icons.visibility_outlined,
                    background: AppColors.softOrange,
                    foreground: AppColors.accent,
                    borderColor: AppColors.softOrangeBorder,
                    onPressed: empty ? null : () => _openPreview(s),
                  ),
                  PillButton(
                    label: 'Print / PDF',
                    icon: Icons.print_outlined,
                    background: const Color(0xFF111111),
                    onPressed: empty ? null : () => _print(s),
                  ),
                  PillButton(
                    label: 'WhatsApp',
                    icon: Icons.chat_outlined,
                    background: AppColors.whatsapp,
                    onPressed: empty ? null : () => _whatsApp(s),
                  ),
                  PillButton(
                    label: 'Share PDF',
                    icon: Icons.share_outlined,
                    background: AppColors.woodDark,
                    onPressed: empty ? null : () => _sharePdf(s),
                  ),
                ],
              ),
              const SizedBox(height: 8),
              PillButton(
                label: 'Copy as Text',
                icon: Icons.copy,
                background: Colors.white,
                foreground: AppColors.woodDark,
                borderColor: AppColors.border,
                onPressed: empty ? null : () => _copy(s),
              ),
            ],
          ),
        ),
        const SizedBox(height: 12),

        // ---- Customer info ----
        AppCard(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              const SectionLabel('Customer & Quotation Info'),
              Row(children: [
                Expanded(child: _infoField('Quotation No.', s.quotationNo, (v) => s.quotationNo = v)),
                const SizedBox(width: 8),
                Expanded(
                  child: _infoField('Date (DD/MM/YYYY)', s.quotationDate, (v) => s.quotationDate = v,
                      suffix: IconButton(
                        icon: const Icon(Icons.today, size: 18),
                        tooltip: 'Today',
                        onPressed: () {
                          final d = DateTime.now();
                          setState(() => s.quotationDate =
                              '${d.day.toString().padLeft(2, '0')}/${d.month.toString().padLeft(2, '0')}/${d.year}');
                        },
                      )),
                ),
              ]),
              const SizedBox(height: 8),
              _infoField('Customer Name', s.customerName, (v) => s.customerName = v,
                  capitalization: TextCapitalization.words),
              const SizedBox(height: 8),
              _infoField('Customer Phone', s.customerPhone, (v) => s.customerPhone = v, keyboard: TextInputType.phone),
              const SizedBox(height: 8),
              _infoField('Address', s.customerAddress, (v) => s.customerAddress = v,
                  capitalization: TextCapitalization.words),
            ],
          ),
        ),
        const SizedBox(height: 12),

        // ---- Quick row ----
        if (_showQuickRow) ...[
          AppCard(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                const SectionLabel('Add Custom Row'),
                TextField(controller: _quickDesc, decoration: const InputDecoration(labelText: 'Description')),
                const SizedBox(height: 8),
                Row(children: [
                  Expanded(child: TextField(controller: _quickSize, decoration: const InputDecoration(labelText: 'Size'))),
                  const SizedBox(width: 8),
                  Expanded(
                    child: TextField(controller: _quickSection, decoration: const InputDecoration(labelText: 'Wood section')),
                  ),
                ]),
                const SizedBox(height: 8),
                Row(children: [
                  SizedBox(
                    width: 80,
                    child: TextField(
                      controller: _quickQty,
                      keyboardType: TextInputType.number,
                      decoration: const InputDecoration(labelText: 'Qty'),
                    ),
                  ),
                  const SizedBox(width: 8),
                  Expanded(
                    child: TextField(
                      controller: _quickRate,
                      keyboardType: const TextInputType.numberWithOptions(decimal: true),
                      decoration: const InputDecoration(labelText: 'Rate ₹'),
                    ),
                  ),
                  const SizedBox(width: 8),
                  PillButton(label: 'Add', icon: Icons.add, minHeight: 46, onPressed: () => _addQuickRow(s)),
                ]),
              ],
            ),
          ),
          const SizedBox(height: 12),
        ],

        // ---- Items ----
        AppCard(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Row(
                children: [
                  const Icon(Icons.checklist, size: 18, color: AppColors.accent),
                  const SizedBox(width: 6),
                  Expanded(
                    child: Text(
                      'Items in Quotation (${items.length})',
                      style: const TextStyle(fontSize: 14, fontWeight: FontWeight.w800, color: AppColors.woodDark),
                    ),
                  ),
                  if (!empty)
                    TextButton(
                      onPressed: () async {
                        final ok = await showDialog<bool>(
                          context: context,
                          builder: (ctx) => AlertDialog(
                            title: const Text('Clear all items?'),
                            actions: [
                              TextButton(onPressed: () => Navigator.pop(ctx, false), child: const Text('Cancel')),
                              TextButton(onPressed: () => Navigator.pop(ctx, true), child: const Text('Clear All')),
                            ],
                          ),
                        );
                        if (ok == true) s.clearQuotation();
                      },
                      style: TextButton.styleFrom(foregroundColor: AppColors.danger),
                      child: const Text('Clear All', style: TextStyle(fontWeight: FontWeight.w800)),
                    ),
                ],
              ),
              if (empty)
                Padding(
                  padding: const EdgeInsets.symmetric(vertical: 20),
                  child: Column(
                    children: [
                      const Text(
                        'No items in quotation yet. Draw a frame or add a row.',
                        textAlign: TextAlign.center,
                        style: TextStyle(fontSize: 12.5, color: AppColors.muted),
                      ),
                      const SizedBox(height: 12),
                      PillButton(label: 'Draw Your Frame', icon: Icons.edit, onPressed: () => s.goTo(Tabs.draw)),
                    ],
                  ),
                )
              else ...[
                const Padding(
                  padding: EdgeInsets.only(top: 6, bottom: 4),
                  child: Row(
                    children: [
                      Expanded(child: _Head('Item')),
                      SizedBox(width: 46, child: _Head('Qty', align: TextAlign.center)),
                      SizedBox(width: 6),
                      SizedBox(width: 74, child: _Head('Rate', align: TextAlign.right)),
                      SizedBox(width: 6),
                      SizedBox(width: 74, child: _Head('Amount', align: TextAlign.right)),
                      SizedBox(width: 36),
                    ],
                  ),
                ),
                for (final (i, it) in items.indexed)
                  _ItemRow(
                    key: ValueKey(it.id),
                    index: i,
                    item: it,
                    onQty: (q) => s.updateQuotationItem(it.id, qty: q),
                    onRate: (r) => s.updateQuotationItem(it.id, unitPrice: r),
                    onDelete: () => s.removeQuotationItem(it.id),
                  ),
              ],
            ],
          ),
        ),
      ],
    );
  }

  Widget _infoField(
    String label,
    String value,
    ValueChanged<String> onChanged, {
    TextInputType? keyboard,
    TextCapitalization capitalization = TextCapitalization.none,
    Widget? suffix,
  }) {
    return _SyncedTextField(
      label: label,
      value: value,
      onChanged: onChanged,
      keyboard: keyboard,
      capitalization: capitalization,
      suffix: suffix,
    );
  }
}

class _Head extends StatelessWidget {
  const _Head(this.text, {this.align = TextAlign.left});
  final String text;
  final TextAlign align;

  @override
  Widget build(BuildContext context) => Text(
        text.toUpperCase(),
        textAlign: align,
        style: const TextStyle(fontSize: 10, fontWeight: FontWeight.w800, color: AppColors.muted, letterSpacing: 0.4),
      );
}

/// Text field whose text follows [value] when changed from outside.
class _SyncedTextField extends StatefulWidget {
  const _SyncedTextField({
    required this.label,
    required this.value,
    required this.onChanged,
    this.keyboard,
    this.capitalization = TextCapitalization.none,
    this.suffix,
  });

  final String label;
  final String value;
  final ValueChanged<String> onChanged;
  final TextInputType? keyboard;
  final TextCapitalization capitalization;
  final Widget? suffix;

  @override
  State<_SyncedTextField> createState() => _SyncedTextFieldState();
}

class _SyncedTextFieldState extends State<_SyncedTextField> {
  late final _c = TextEditingController(text: widget.value);

  @override
  void didUpdateWidget(covariant _SyncedTextField old) {
    super.didUpdateWidget(old);
    if (widget.value != _c.text) _c.text = widget.value;
  }

  @override
  void dispose() {
    _c.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => TextField(
        controller: _c,
        onChanged: widget.onChanged,
        keyboardType: widget.keyboard,
        textCapitalization: widget.capitalization,
        onTapOutside: (_) => FocusScope.of(context).unfocus(),
        decoration: InputDecoration(labelText: widget.label, suffixIcon: widget.suffix),
      );
}

class _ItemRow extends StatelessWidget {
  const _ItemRow({
    super.key,
    required this.index,
    required this.item,
    required this.onQty,
    required this.onRate,
    required this.onDelete,
  });

  final int index;
  final QuotationItem item;
  final ValueChanged<int> onQty;
  final ValueChanged<double> onRate;
  final VoidCallback onDelete;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(vertical: 8),
      decoration: const BoxDecoration(border: Border(top: BorderSide(color: Color(0xFFEFE4D4)))),
      child: Row(
        children: [
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  children: [
                    Flexible(
                      child: Text(
                        '${index + 1}. ${item.description}',
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                        style: const TextStyle(fontSize: 12.5, fontWeight: FontWeight.w800, color: AppColors.ink),
                      ),
                    ),
                    if (item.isLive)
                      Container(
                        margin: const EdgeInsets.only(left: 4),
                        padding: const EdgeInsets.symmetric(horizontal: 5, vertical: 1),
                        decoration: BoxDecoration(
                          color: const Color(0xFFD1FAE5),
                          borderRadius: BorderRadius.circular(99),
                        ),
                        child: const Text('LIVE',
                            style: TextStyle(fontSize: 9, fontWeight: FontWeight.w800, color: Color(0xFF065F46))),
                      ),
                  ],
                ),
                Text(
                  '${item.sizeLine} • ${item.sectionLabel}',
                  maxLines: 2,
                  overflow: TextOverflow.ellipsis,
                  style: const TextStyle(fontSize: 10.5, color: AppColors.muted),
                ),
              ],
            ),
          ),
          SizedBox(
            width: 46,
            child: NumField(
              value: item.qty,
              integer: true,
              dense: true,
              fontSize: 13,
              textAlign: TextAlign.center,
              onChanged: (t) => onQty(math.max(1, int.tryParse(t) ?? 1)),
            ),
          ),
          const SizedBox(width: 6),
          SizedBox(
            width: 74,
            child: NumField(
              value: item.unitPrice,
              dense: true,
              fontSize: 13,
              textAlign: TextAlign.right,
              onChanged: (t) => onRate(math.max(0, parseOr(t, 0))),
            ),
          ),
          const SizedBox(width: 6),
          SizedBox(
            width: 74,
            child: Text(
              '₹${formatINR(item.amount)}',
              textAlign: TextAlign.right,
              maxLines: 2,
              style: const TextStyle(fontSize: 11.5, fontWeight: FontWeight.w900, color: AppColors.woodDark),
            ),
          ),
          SizedBox(
            width: 36,
            child: IconButton(
              onPressed: onDelete,
              padding: EdgeInsets.zero,
              icon: const Icon(Icons.delete_outline, size: 19, color: AppColors.danger),
              tooltip: 'Delete',
            ),
          ),
        ],
      ),
    );
  }
}
