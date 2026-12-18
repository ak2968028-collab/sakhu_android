import 'dart:math' as math;

import 'package:material_ui/material_ui.dart';
import 'package:provider/provider.dart';

import '../data/shop.dart';
import '../models/models.dart';
import '../services/timber.dart';
import '../state/app_state.dart';
import '../theme.dart';
import '../widgets/common.dart';
import '../widgets/frame_drawer.dart';

class DrawScreen extends StatefulWidget {
  const DrawScreen({super.key});

  @override
  State<DrawScreen> createState() => _DrawScreenState();
}

class _DrawScreenState extends State<DrawScreen> {
  // "Single Wood" tab
  double _ft = 7;
  double _in = 0;
  double _w = 5;
  double _b = 3;
  int _qty = 1;
  int? _seenNonce;

  @override
  Widget build(BuildContext context) {
    final s = context.watch<AppState>();

    // Apply a preset picked on the Home screen to the single-wood fields too.
    final preset = s.presetSection;
    if (preset != null && preset.nonce != _seenNonce) {
      _seenNonce = preset.nonce;
      _w = preset.widthIn;
      _b = preset.breadthIn;
    }

    final len = sumFtIn([(_ft, _in)]);
    final calc = calculateTimberPrice(len.decimalFt, _w, _b, s.rate, qty: _qty);

    return ListView(
      padding: const EdgeInsets.fromLTRB(12, 14, 12, 24),
      keyboardDismissBehavior: ScrollViewKeyboardDismissBehavior.onDrag,
      children: [
        Row(
          crossAxisAlignment: CrossAxisAlignment.end,
          children: [
            const Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    'Draw Wood Frame',
                    style: TextStyle(fontSize: 19, fontWeight: FontWeight.w900, color: AppColors.woodDark),
                  ),
                  Text(
                    'Draw lines & enter sizes — then open Quotation',
                    style: TextStyle(fontSize: 11.5, color: AppColors.muted),
                  ),
                ],
              ),
            ),
            SizedBox(
              width: 92,
              child: NumField(
                label: 'Rate (₹)',
                value: s.rate,
                onChanged: (t) => s.setRate(math.max(1, parseOr(t, ShopInfo.ratePerUnit))),
              ),
            ),
          ],
        ),
        const SizedBox(height: 8),
        Align(
          alignment: Alignment.centerRight,
          child: PillButton(
            label: 'Quotation (${s.combinedItems.length})',
            icon: Icons.request_quote,
            background: AppColors.woodDark,
            onPressed: () => s.goTo(Tabs.quote),
          ),
        ),
        const SizedBox(height: 12),
        Container(
          decoration: BoxDecoration(
            color: Colors.white,
            borderRadius: BorderRadius.circular(16),
            border: Border.all(color: AppColors.border),
            boxShadow: const [BoxShadow(color: Color(0x14000000), blurRadius: 8, offset: Offset(0, 2))],
          ),
          clipBehavior: Clip.antiAlias,
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Container(
                color: AppColors.tabBar,
                padding: const EdgeInsets.all(6),
                child: Row(
                  children: [
                    _tabButton('Draw Frame', s.activeDrawTab == DrawTab.draw, () => s.setActiveDrawTab(DrawTab.draw)),
                    const SizedBox(width: 6),
                    _tabButton('Single Wood', s.activeDrawTab == DrawTab.single, () => s.setActiveDrawTab(DrawTab.single)),
                  ],
                ),
              ),
              Padding(
                padding: const EdgeInsets.all(12),
                // Offstage keeps the drawer's bars alive while on the other tab.
                child: Stack(
                  children: [
                    Offstage(
                      offstage: s.activeDrawTab != DrawTab.draw,
                      child: FrameDrawer(
                        rate: s.rate,
                        presetSection: s.presetSection,
                        onLiveChange: s.setLiveFrameData,
                        onAddToQuotation: (data) {
                          s.saveCurrentFrame(data);
                          s.goTo(Tabs.quote);
                          showToast(context, 'Frame saved to quotation');
                        },
                      ),
                    ),
                    if (s.activeDrawTab == DrawTab.single) _singleWood(s, len, calc),
                  ],
                ),
              ),
            ],
          ),
        ),
      ],
    );
  }

  Widget _tabButton(String label, bool active, VoidCallback onTap) {
    return Expanded(
      child: Material(
        color: active ? Colors.white : Colors.transparent,
        borderRadius: BorderRadius.circular(12),
        elevation: active ? 1 : 0,
        child: InkWell(
          borderRadius: BorderRadius.circular(12),
          onTap: onTap,
          child: Container(
            height: 44,
            alignment: Alignment.center,
            child: Text(
              label,
              style: TextStyle(
                fontSize: 13.5,
                fontWeight: FontWeight.w800,
                color: active ? AppColors.woodDark : AppColors.muted,
              ),
            ),
          ),
        ),
      ),
    );
  }

  Widget _singleWood(AppState s, SummedLength len, TimberCalculation calc) {
    Widget field(String label, num value, ValueChanged<String> onChanged, {bool integer = false}) =>
        NumField(label: label, value: value, onChanged: onChanged, integer: integer);

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        AppCard(
          color: AppColors.warmCard,
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              const Text(
                'Single Wood Dimensions',
                style: TextStyle(fontSize: 14, fontWeight: FontWeight.w800, color: AppColors.woodDark),
              ),
              const SizedBox(height: 10),
              Row(children: [
                Expanded(child: field('Length (Feet)', _ft, (t) => setState(() => _ft = math.max(0, parseOr(t, 0))))),
                const SizedBox(width: 10),
                Expanded(child: field('Inches', _in, (t) => setState(() => _in = math.max(0, parseOr(t, 0))))),
              ]),
              const SizedBox(height: 10),
              Row(children: [
                Expanded(child: field('Width (in)', _w, (t) => setState(() => _w = math.max(0.5, parseOr(t, 0.5))))),
                const SizedBox(width: 10),
                Expanded(child: field('Breadth (in)', _b, (t) => setState(() => _b = math.max(0.5, parseOr(t, 0.5))))),
                const SizedBox(width: 10),
                Expanded(
                  child: field('Quantity', _qty, (t) => setState(() => _qty = math.max(1, int.tryParse(t) ?? 1)),
                      integer: true),
                ),
              ]),
            ],
          ),
        ),
        const SizedBox(height: 12),
        AppCard(
          color: AppColors.warmCard,
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              _row('Length', '${fmtNum(len.normFt)} ft ${fmtNum(len.normIn)} in', dashed: true),
              _row('Section', '${fmtNum(_w)}" × ${fmtNum(_b)}"'),
              const SizedBox(height: 10),
              Container(
                padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 14),
                decoration: BoxDecoration(color: AppColors.woodDark, borderRadius: BorderRadius.circular(12)),
                child: Row(
                  children: [
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          const Text('Wood Price', style: TextStyle(fontSize: 12, color: AppColors.gold)),
                          Text(
                            '₹${formatINR(calc.priceTotal)}',
                            style: const TextStyle(fontSize: 24, fontWeight: FontWeight.w900, color: Colors.white),
                          ),
                        ],
                      ),
                    ),
                    Text(
                      '$_qty ${_qty == 1 ? 'piece' : 'pieces'}',
                      style: const TextStyle(fontSize: 12, color: AppColors.gold),
                    ),
                  ],
                ),
              ),
            ],
          ),
        ),
        const SizedBox(height: 12),
        PillButton(
          label: 'Add to Quotation',
          icon: Icons.add,
          minHeight: 48,
          onPressed: () {
            s.addQuotationItem(QuotationItem(
              description: 'Desi Sakhu Wood',
              sizeLine: "${fmtNum(len.normFt)}'-${fmtNum(len.normIn)}\" Length",
              sectionLabel: '${fmtNum(_w)}" × ${fmtNum(_b)}"',
              qty: _qty,
              unitPrice: round2(calc.priceOne),
            ));
            s.goTo(Tabs.quote);
            showToast(context, 'Added to quotation');
          },
        ),
      ],
    );
  }

  Widget _row(String label, String value, {bool dashed = false}) {
    return Container(
      padding: const EdgeInsets.symmetric(vertical: 6),
      decoration: dashed ? const BoxDecoration(border: Border(bottom: BorderSide(color: AppColors.border))) : null,
      child: Row(
        mainAxisAlignment: MainAxisAlignment.spaceBetween,
        children: [
          Text(label, style: const TextStyle(fontSize: 13, color: AppColors.muted)),
          Text(value, style: const TextStyle(fontSize: 13, fontWeight: FontWeight.w800)),
        ],
      ),
    );
  }
}
