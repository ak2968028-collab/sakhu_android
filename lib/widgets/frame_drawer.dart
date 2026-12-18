import 'dart:math' as math;

import 'package:flutter/gestures.dart';
import 'package:material_ui/material_ui.dart';

import '../data/shop.dart';
import '../models/models.dart';
import '../services/timber.dart';
import '../state/app_state.dart';
import '../theme.dart';
import 'common.dart';

// Canvas coordinate space (same as the web SVG viewBox).
const double kSvgW = 440;
const double kSvgH = 300;
const double kGrid = 20;

double _snap(double v, double max) {
  final s = (v / kGrid).round() * kGrid;
  return s.clamp(kGrid, max - kGrid).toDouble();
}

Offset _snapPoint(Offset p) => Offset(_snap(p.dx, kSvgW), _snap(p.dy, kSvgH));

Offset _snapEndpoint(Offset start, Offset current, bool straightLock) {
  var x = _snap(current.dx, kSvgW);
  var y = _snap(current.dy, kSvgH);
  if (straightLock) {
    if ((x - start.dx).abs() >= (y - start.dy).abs()) {
      y = start.dy;
    } else {
      x = start.dx;
    }
  }
  return Offset(x, y);
}

String orientationLabel(DrawnWoodBar bar) {
  if (bar.label != null) return bar.label!;
  final dx = (bar.x2 - bar.x1).abs();
  final dy = (bar.y2 - bar.y1).abs();
  if (dx > dy * 2) return 'Horizontal';
  if (dy > dx * 2) return 'Vertical';
  return 'Angled';
}

String frameTitle(int n) {
  if (n == 3) return 'Wooden Door (U-Type)';
  if (n >= 4) return 'Window / Frame ($n pcs)';
  if (n > 0) return 'Wood Frame ($n pcs)';
  return 'Wood Frame';
}

enum FrameTemplate { uDoor, doorBox, window1, window2, blank }

class _Tpl {
  final String label;
  final double w, b;
  final List<DrawnWoodBar> bars;
  const _Tpl(this.label, this.w, this.b, this.bars);
}

DrawnWoodBar _b(double x1, double y1, double x2, double y2, double ft, double inch, String label) =>
    DrawnWoodBar(id: '', x1: x1, y1: y1, x2: x2, y2: y2, ft: ft, inch: inch, label: label);

final Map<FrameTemplate, _Tpl> _kTemplates = {
  FrameTemplate.blank: const _Tpl('Blank', 5, 3, []),
  FrameTemplate.uDoor: _Tpl('U-Door', 5, 3, [
    _b(120, 50, 120, 260, 7, 0, 'Left Side'),
    _b(320, 50, 320, 260, 7, 0, 'Right Side'),
    _b(120, 50, 320, 50, 3, 6, 'Top Head'),
  ]),
  FrameTemplate.doorBox: _Tpl('Full Box', 5, 3, [
    _b(120, 50, 120, 250, 7, 0, 'Left Side'),
    _b(320, 50, 320, 250, 7, 0, 'Right Side'),
    _b(120, 50, 320, 50, 3, 6, 'Top Head'),
    _b(120, 250, 320, 250, 3, 6, 'Bottom'),
  ]),
  FrameTemplate.window1: _Tpl('Window 1-Bar', 4, 3, [
    _b(100, 50, 100, 250, 4, 0, 'Left Side'),
    _b(340, 50, 340, 250, 4, 0, 'Right Side'),
    _b(100, 50, 340, 50, 4, 0, 'Top'),
    _b(100, 250, 340, 250, 4, 0, 'Bottom'),
    _b(220, 50, 220, 250, 4, 0, 'Center Bar'),
  ]),
  FrameTemplate.window2: _Tpl('Window 2-Bar', 4, 3, [
    _b(80, 50, 80, 250, 4, 0, 'Left Side'),
    _b(360, 50, 360, 250, 4, 0, 'Right Side'),
    _b(80, 50, 360, 50, 5, 0, 'Top'),
    _b(80, 250, 360, 250, 5, 0, 'Bottom'),
    _b(173, 50, 173, 250, 4, 0, 'Bar 1'),
    _b(267, 50, 267, 250, 4, 0, 'Bar 2'),
  ]),
};

/// Port of ManualFrameDrawer.tsx — template shapes, 1-tap bars, freehand
/// drawing, per-piece size prompt, common wood section and live price.
class FrameDrawer extends StatefulWidget {
  const FrameDrawer({
    super.key,
    required this.rate,
    required this.presetSection,
    required this.onAddToQuotation,
    required this.onLiveChange,
  });

  final double rate;
  final PresetSection? presetSection;
  final ValueChanged<LiveFrameData> onAddToQuotation;
  final void Function(LiveFrameData data, bool userInteracted) onLiveChange;

  @override
  State<FrameDrawer> createState() => _FrameDrawerState();
}

class _FrameDrawerState extends State<FrameDrawer> {
  late List<DrawnWoodBar> _bars;
  bool _freehand = false;
  final bool _straightLock = true;
  bool _userInteracted = false;

  Offset? _dragStart;
  Offset? _dragCurrent;
  Offset? _tapStart;

  String? _selectedId;
  double _widthIn = 5;
  double _breadthIn = 3;
  int _qty = 1;
  int _idSeq = 0;

  String _newId() => 'bar-${DateTime.now().microsecondsSinceEpoch}-${_idSeq++}';

  @override
  void initState() {
    super.initState();
    _bars = [
      for (final (i, b) in _kTemplates[FrameTemplate.uDoor]!.bars.indexed) b.copyWith(id: 'init-$i'),
    ];
    final p = widget.presetSection;
    if (p != null) {
      _widthIn = p.widthIn;
      _breadthIn = p.breadthIn;
    }
    _emit();
  }

  @override
  void didUpdateWidget(covariant FrameDrawer old) {
    super.didUpdateWidget(old);
    final p = widget.presetSection;
    if (p != null && p.nonce != old.presetSection?.nonce) {
      _widthIn = p.widthIn;
      _breadthIn = p.breadthIn;
      _emit();
    } else if (widget.rate != old.rate) {
      _emit();
    }
  }

  SummedLength get _totalLen => sumFtIn(_bars.map((b) => (b.ft, b.inch)));

  TimberCalculation get _calc =>
      calculateTimberPrice(_totalLen.decimalFt, _widthIn, _breadthIn, widget.rate, qty: _qty);

  LiveFrameData _liveData() {
    final len = _totalLen;
    final calc = _calc;
    return LiveFrameData(
      title: frameTitle(_bars.length),
      sizeSummary: "${fmtNum(len.normFt)}'-${fmtNum(len.normIn)}\" Total (${_bars.length} pcs)",
      sectionLabel: '${fmtNum(_widthIn)}" × ${fmtNum(_breadthIn)}"',
      qty: _qty,
      unitPrice: round2(calc.priceOne),
      totalPrice: calc.priceTotal,
      bars: List.of(_bars),
      hasValidLength: _bars.isNotEmpty && len.decimalFt > 0,
    );
  }

  /// Report the current frame to app state after this frame finishes building.
  void _emit() {
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (mounted) widget.onLiveChange(_liveData(), _userInteracted);
    });
  }

  void _update(VoidCallback fn) {
    setState(fn);
    _emit();
  }

  // ---------------- Size prompt ----------------

  Future<void> _openSizePrompt(String barId) async {
    final idx = _bars.indexWhere((b) => b.id == barId);
    if (idx < 0) return;
    final bar = _bars[idx];
    DrawnWoodBar? prev;
    for (var i = idx - 1; i >= 0; i--) {
      if (_bars[i].hasSize) {
        prev = _bars[i];
        break;
      }
    }

    setState(() => _selectedId = barId);
    final res = await showModalBottomSheet<_PromptResult>(
      context: context,
      isScrollControlled: true,
      showDragHandle: true,
      backgroundColor: Colors.white,
      builder: (_) => _SizePromptSheet(
        pieceNo: idx + 1,
        total: _bars.length,
        orientation: orientationLabel(bar),
        initialFt: bar.ft,
        initialIn: bar.inch,
        previousNo: prev == null ? null : _bars.indexOf(prev) + 1,
        previous: prev,
        hasNext: idx + 1 < _bars.length,
      ),
    );
    if (!mounted) return;
    setState(() => _selectedId = null);
    if (res == null) return;

    switch (res.action) {
      case _PromptAction.save:
      case _PromptAction.next:
        _update(() {
          _userInteracted = true;
          _bars = [for (final b in _bars) b.id == barId ? b.copyWith(ft: res.ft, inch: res.inch) : b];
        });
        if (res.action == _PromptAction.next) {
          final nextIdx = _bars.indexWhere((b) => b.id == barId) + 1;
          if (nextIdx > 0 && nextIdx < _bars.length) {
            await _openSizePrompt(_bars[nextIdx].id);
          }
        }
      case _PromptAction.delete:
        _update(() {
          _userInteracted = true;
          _bars = _bars.where((b) => b.id != barId).toList();
        });
    }
  }

  // ---------------- Actions ----------------

  void _quickAddBar(String kind) {
    const vertXs = [100.0, 340.0, 220.0, 160.0, 280.0];
    const horizYs = [50.0, 250.0, 150.0, 100.0, 200.0];
    final vertCount = _bars.where((b) => (b.x2 - b.x1).abs() < 20).length;
    final horizCount = _bars.where((b) => (b.y2 - b.y1).abs() < 20).length;
    final id = _newId();

    final DrawnWoodBar bar;
    if (kind == 'vertical') {
      final x = vertXs[vertCount % vertXs.length];
      bar = DrawnWoodBar(id: id, x1: x, y1: 50, x2: x, y2: 250, ft: 0, inch: 0, label: 'Vertical #${vertCount + 1}');
    } else if (kind == 'horizontal') {
      final y = horizYs[horizCount % horizYs.length];
      bar = DrawnWoodBar(id: id, x1: 100, y1: y, x2: 340, y2: y, ft: 0, inch: 0, label: 'Horizontal #${horizCount + 1}');
    } else {
      final x = vertCount % 2 == 0 ? 220.0 : 170.0;
      bar = DrawnWoodBar(id: id, x1: x, y1: 50, x2: x, y2: 250, ft: 0, inch: 0, label: 'Center Bar');
    }
    _update(() {
      _userInteracted = true;
      _bars = [..._bars, bar];
    });
    _openSizePrompt(id);
  }

  void _loadTemplate(FrameTemplate type) {
    final tpl = _kTemplates[type]!;
    final stamp = DateTime.now().microsecondsSinceEpoch;
    _update(() {
      _tapStart = null;
      _dragStart = null;
      _dragCurrent = null;
      _userInteracted = true;
      _bars = [for (final (i, b) in tpl.bars.indexed) b.copyWith(id: '${type.name}-$stamp-$i')];
      if (type != FrameTemplate.blank) {
        _widthIn = tpl.w;
        _breadthIn = tpl.b;
      }
    });
    if (type != FrameTemplate.blank && _bars.isNotEmpty) {
      _openSizePrompt(_bars.first.id);
    }
  }

  void _commitFreehandBar(Offset p1, Offset p2) {
    if ((p2 - p1).distance < kGrid) return;
    final bar = DrawnWoodBar(id: _newId(), x1: p1.dx, y1: p1.dy, x2: p2.dx, y2: p2.dy, ft: 0, inch: 0);
    _update(() {
      _userInteracted = true;
      _bars = [..._bars, bar];
    });
    _openSizePrompt(bar.id);
  }

  // ---------------- Canvas input ----------------

  void _onPointerDown(Offset raw) {
    final pt = _snapPoint(raw);
    if (_tapStart != null) {
      final end = _snapEndpoint(_tapStart!, pt, _straightLock);
      final start = _tapStart!;
      setState(() {
        _tapStart = null;
        _dragStart = null;
        _dragCurrent = null;
      });
      _commitFreehandBar(start, end);
      return;
    }
    setState(() {
      _dragStart = pt;
      _dragCurrent = pt;
    });
  }

  void _onPointerMove(Offset raw) {
    final pt = _snapPoint(raw);
    final anchor = _dragStart ?? _tapStart;
    if (anchor != null) setState(() => _dragCurrent = _snapEndpoint(anchor, pt, _straightLock));
  }

  void _onPointerUp(Offset raw) {
    final start = _dragStart;
    if (start == null) return;
    final end = _snapEndpoint(start, _snapPoint(raw), _straightLock);
    if ((end - start).distance >= kGrid) {
      setState(() {
        _dragStart = null;
        _dragCurrent = null;
      });
      _commitFreehandBar(start, end);
    } else {
      setState(() {
        _tapStart = start;
        _dragStart = null;
        _dragCurrent = start;
      });
    }
  }

  String? _hitBar(Offset p) {
    for (final b in _bars.reversed) {
      if (_distToSegment(p, Offset(b.x1, b.y1), Offset(b.x2, b.y2)) <= 20) return b.id;
    }
    return null;
  }

  static double _distToSegment(Offset p, Offset a, Offset b) {
    final ab = b - a;
    final len2 = ab.dx * ab.dx + ab.dy * ab.dy;
    if (len2 == 0) return (p - a).distance;
    final t = (((p - a).dx * ab.dx + (p - a).dy * ab.dy) / len2).clamp(0.0, 1.0);
    return (p - (a + ab * t)).distance;
  }

  Widget _buildCanvas() {
    return Container(
      decoration: BoxDecoration(
        color: const Color(0xFFFFFDF9),
        borderRadius: BorderRadius.circular(16),
        border: Border.all(color: AppColors.inputBorder, width: 2),
      ),
      clipBehavior: Clip.antiAlias,
      child: AspectRatio(
        aspectRatio: kSvgW / kSvgH,
        child: LayoutBuilder(builder: (context, cons) {
          final scale = cons.maxWidth / kSvgW;
          Offset toSvg(Offset local) => local / scale;

          final painter = CustomPaint(
            size: Size.infinite,
            painter: _FramePainter(
              bars: _bars,
              selectedId: _selectedId,
              previewStart: _dragStart ?? _tapStart,
              previewEnd: _dragCurrent,
              freehand: _freehand,
            ),
          );

          if (!_freehand) {
            return GestureDetector(
              behavior: HitTestBehavior.opaque,
              onTapUp: (d) {
                final id = _hitBar(toSvg(d.localPosition));
                if (id != null) _openSizePrompt(id);
              },
              child: painter,
            );
          }

          // Freehand: claim the touch immediately so the page doesn't scroll.
          return RawGestureDetector(
            behavior: HitTestBehavior.opaque,
            gestures: {
              EagerGestureRecognizer: GestureRecognizerFactoryWithHandlers<EagerGestureRecognizer>(
                EagerGestureRecognizer.new,
                (_) {},
              ),
            },
            child: Listener(
              behavior: HitTestBehavior.opaque,
              onPointerDown: (e) => _onPointerDown(toSvg(e.localPosition)),
              onPointerMove: (e) => _onPointerMove(toSvg(e.localPosition)),
              onPointerUp: (e) => _onPointerUp(toSvg(e.localPosition)),
              child: painter,
            ),
          );
        }),
      ),
    );
  }

  // ---------------- Build ----------------

  @override
  Widget build(BuildContext context) {
    final len = _totalLen;
    final calc = _calc;
    final matchedSection = kCommonWoodSections
        .where((s) => s.widthIn == _widthIn && s.breadthIn == _breadthIn)
        .map((s) => s.label)
        .firstOrNull;
    final sectionKey = matchedSection ?? 'custom';
    final canSave = _bars.isNotEmpty && len.decimalFt > 0;

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Row(
          children: [
            const Expanded(
              child: Text(
                '1. Pick Ready Shape (or + Add Bar Below)',
                style: TextStyle(fontSize: 12, fontWeight: FontWeight.w800, color: AppColors.woodDark),
              ),
            ),
            if (_bars.isNotEmpty)
              TextButton(
                onPressed: () => _openSizePrompt(_bars.first.id),
                style: TextButton.styleFrom(
                  foregroundColor: AppColors.accent,
                  padding: const EdgeInsets.symmetric(horizontal: 6),
                  minimumSize: const Size(0, 30),
                ),
                child: const Text(
                  'Edit All Sizes',
                  style: TextStyle(fontSize: 11.5, fontWeight: FontWeight.w800, decoration: TextDecoration.underline),
                ),
              ),
          ],
        ),
        const SizedBox(height: 4),
        Row(
          children: [
            for (final t in FrameTemplate.values)
              Expanded(
                child: Padding(
                  padding: const EdgeInsets.symmetric(horizontal: 2),
                  child: OutlinedButton(
                    onPressed: () => _loadTemplate(t),
                    style: OutlinedButton.styleFrom(
                      backgroundColor: AppColors.bg,
                      foregroundColor: AppColors.woodDark,
                      side: const BorderSide(color: AppColors.border),
                      minimumSize: const Size(0, 44),
                      padding: const EdgeInsets.symmetric(horizontal: 2, vertical: 4),
                      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12)),
                    ),
                    child: Text(
                      _kTemplates[t]!.label,
                      textAlign: TextAlign.center,
                      style: const TextStyle(fontSize: 10.5, height: 1.1, fontWeight: FontWeight.w800),
                    ),
                  ),
                ),
              ),
          ],
        ),
        const SizedBox(height: 10),
        _buildCanvas(),
        if (_freehand)
          const Padding(
            padding: EdgeInsets.only(top: 6),
            child: Text(
              'Freehand ON: drag a finger, or tap 2 points, to draw a straight wood bar.',
              style: TextStyle(fontSize: 11, color: AppColors.accent, fontWeight: FontWeight.w600),
            ),
          ),
        const SizedBox(height: 10),
        Row(
          children: [
            Expanded(
              child: PillButton(
                label: 'Vertical',
                icon: Icons.add,
                background: AppColors.woodDark,
                onPressed: () => _quickAddBar('vertical'),
              ),
            ),
            const SizedBox(width: 6),
            Expanded(
              child: PillButton(
                label: 'Horizontal',
                icon: Icons.add,
                background: AppColors.woodDark,
                onPressed: () => _quickAddBar('horizontal'),
              ),
            ),
            const SizedBox(width: 6),
            Expanded(
              child: PillButton(
                label: 'Center Bar',
                icon: Icons.add,
                background: Colors.white,
                foreground: AppColors.woodDark,
                borderColor: AppColors.woodDark,
                onPressed: () => _quickAddBar('divider'),
              ),
            ),
          ],
        ),
        if (_bars.isNotEmpty) ...[
          const SizedBox(height: 10),
          Wrap(
            spacing: 6,
            runSpacing: 6,
            children: [
              for (final (i, b) in _bars.indexed)
                ActionChip(
                  onPressed: () => _openSizePrompt(b.id),
                  backgroundColor: AppColors.bg,
                  side: const BorderSide(color: Color(0xFFDECBB3)),
                  shape: const StadiumBorder(),
                  visualDensity: VisualDensity.compact,
                  label: Text(
                    "#${i + 1}: ${fmtNum(b.ft)}' ${fmtNum(b.inch)}\"",
                    style: const TextStyle(fontSize: 12, fontWeight: FontWeight.w800, color: AppColors.woodDark),
                  ),
                ),
            ],
          ),
        ],
        const SizedBox(height: 10),
        Row(
          children: [
            OutlinedButton.icon(
              onPressed: () => setState(() {
                _tapStart = null;
                _dragStart = null;
                _dragCurrent = null;
                _freehand = !_freehand;
              }),
              icon: const Icon(Icons.edit, size: 15),
              label: Text(
                _freehand ? 'Freehand: ON' : 'Freehand: OFF',
                style: const TextStyle(fontSize: 12, fontWeight: FontWeight.w800),
              ),
              style: OutlinedButton.styleFrom(
                foregroundColor: _freehand ? AppColors.accent : AppColors.muted,
                backgroundColor: _freehand ? const Color(0xFFFFF5EB) : Colors.white,
                side: BorderSide(color: _freehand ? AppColors.accent : AppColors.border),
                minimumSize: const Size(0, 40),
                padding: const EdgeInsets.symmetric(horizontal: 10),
                shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(10)),
              ),
            ),
            const Spacer(),
            _smallOutlined(
              icon: Icons.undo,
              label: 'Undo',
              onPressed: _bars.isEmpty
                  ? null
                  : () => _update(() {
                        _tapStart = null;
                        _userInteracted = true;
                        _bars = _bars.sublist(0, _bars.length - 1);
                      }),
            ),
            const SizedBox(width: 6),
            _smallOutlined(
              icon: Icons.cleaning_services_outlined,
              label: 'Clear',
              onPressed: _bars.isEmpty ? null : () => _loadTemplate(FrameTemplate.blank),
            ),
          ],
        ),
        const SizedBox(height: 16),

        // ---- 2. Common wood size ----
        AppCard(
          color: AppColors.warmCard,
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              const Text(
                '2. Common Wood Size (This Frame)',
                style: TextStyle(fontSize: 14, fontWeight: FontWeight.w800, color: AppColors.woodDark),
              ),
              const SizedBox(height: 2),
              const Text(
                'Choose a common wood section for this frame or enter custom width × breadth.',
                style: TextStyle(fontSize: 11.5, color: AppColors.muted),
              ),
              const SizedBox(height: 10),
              DropdownButtonFormField<String>(
                key: ValueKey(sectionKey),
                initialValue: sectionKey,
                isExpanded: true,
                style: const TextStyle(fontSize: 14, fontWeight: FontWeight.w700, color: AppColors.ink),
                items: [
                  for (final s in kCommonWoodSections)
                    DropdownMenuItem(value: s.label, child: Text(s.label, overflow: TextOverflow.ellipsis)),
                  if (sectionKey == 'custom')
                    DropdownMenuItem(
                      value: 'custom',
                      child: Text('Custom (${fmtNum(_widthIn)}" × ${fmtNum(_breadthIn)}")'),
                    ),
                ],
                onChanged: (v) {
                  final match = kCommonWoodSections.where((s) => s.label == v).firstOrNull;
                  if (match == null) return;
                  _update(() {
                    _userInteracted = true;
                    _widthIn = match.widthIn;
                    _breadthIn = match.breadthIn;
                  });
                },
              ),
              const SizedBox(height: 10),
              Row(
                children: [
                  Expanded(
                    child: NumField(
                      label: 'Width (in)',
                      value: _widthIn,
                      onChanged: (t) => _update(() {
                        _userInteracted = true;
                        _widthIn = math.max(0.5, parseOr(t, 0.5));
                      }),
                    ),
                  ),
                  const SizedBox(width: 8),
                  Expanded(
                    child: NumField(
                      label: 'Breadth (in)',
                      value: _breadthIn,
                      onChanged: (t) => _update(() {
                        _userInteracted = true;
                        _breadthIn = math.max(0.5, parseOr(t, 0.5));
                      }),
                    ),
                  ),
                  const SizedBox(width: 8),
                  Expanded(
                    child: NumField(
                      label: 'Quantity',
                      value: _qty,
                      integer: true,
                      onChanged: (t) => _update(() {
                        _userInteracted = true;
                        _qty = math.max(1, int.tryParse(t) ?? 1);
                      }),
                    ),
                  ),
                ],
              ),
            ],
          ),
        ),
        const SizedBox(height: 12),

        // ---- Summary & price ----
        AppCard(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              _summaryRow(
                'Total Length',
                '${fmtNum(len.normFt)} ft ${fmtNum(len.normIn)} in (${len.decimalFt.toStringAsFixed(2)} ft)',
                dashed: true,
              ),
              _summaryRow(
                'Common Section',
                '${fmtNum(_widthIn)}" × ${fmtNum(_breadthIn)}" (${_bars.length} ${_bars.length == 1 ? 'piece' : 'pieces'})',
              ),
              const SizedBox(height: 10),
              Container(
                padding: const EdgeInsets.all(14),
                decoration: BoxDecoration(color: AppColors.woodDark, borderRadius: BorderRadius.circular(12)),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    const Text('Estimated Frame Price', style: TextStyle(fontSize: 12, color: AppColors.gold)),
                    Text(
                      '₹${formatINR(calc.priceTotal)}',
                      style: const TextStyle(fontSize: 24, fontWeight: FontWeight.w900, color: Colors.white),
                    ),
                    const SizedBox(height: 10),
                    PillButton(
                      label: 'Save to Quotation',
                      icon: Icons.add,
                      minHeight: 46,
                      onPressed: canSave ? () => widget.onAddToQuotation(_liveData()) : null,
                    ),
                  ],
                ),
              ),
            ],
          ),
        ),
      ],
    );
  }

  Widget _smallOutlined({required IconData icon, required String label, VoidCallback? onPressed}) {
    return OutlinedButton.icon(
      onPressed: onPressed,
      icon: Icon(icon, size: 15),
      label: Text(label, style: const TextStyle(fontSize: 12, fontWeight: FontWeight.w700)),
      style: OutlinedButton.styleFrom(
        foregroundColor: AppColors.woodDark,
        backgroundColor: Colors.white,
        side: const BorderSide(color: AppColors.border),
        minimumSize: const Size(0, 40),
        padding: const EdgeInsets.symmetric(horizontal: 10),
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(10)),
      ),
    );
  }
}

Widget _summaryRow(String label, String value, {bool dashed = false}) {
  return Container(
    padding: const EdgeInsets.symmetric(vertical: 6),
    decoration: dashed
        ? const BoxDecoration(border: Border(bottom: BorderSide(color: AppColors.border)))
        : null,
    child: Row(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(label, style: const TextStyle(fontSize: 13, color: AppColors.muted)),
        const SizedBox(width: 12),
        Expanded(
          child: Text(
            value,
            textAlign: TextAlign.right,
            style: const TextStyle(fontSize: 13, fontWeight: FontWeight.w800, color: AppColors.ink),
          ),
        ),
      ],
    ),
  );
}

// ---------------- Painter ----------------

class _FramePainter extends CustomPainter {
  _FramePainter({
    required this.bars,
    required this.selectedId,
    required this.previewStart,
    required this.previewEnd,
    required this.freehand,
  });

  final List<DrawnWoodBar> bars;
  final String? selectedId;
  final Offset? previewStart;
  final Offset? previewEnd;
  final bool freehand;

  void _text(Canvas c, String s, Offset center, double size, Color color, {FontWeight w = FontWeight.w700}) {
    final tp = TextPainter(
      text: TextSpan(text: s, style: TextStyle(fontSize: size, fontWeight: w, color: color)),
      textAlign: TextAlign.center,
      textDirection: TextDirection.ltr,
    )..layout(maxWidth: kSvgW - 20);
    tp.paint(c, center - Offset(tp.width / 2, tp.height / 2));
  }

  @override
  void paint(Canvas canvas, Size size) {
    canvas.save();
    canvas.scale(size.width / kSvgW);

    final dot = Paint()..color = const Color(0xFFD3C2AC);
    for (double x = 0; x <= kSvgW; x += kGrid) {
      for (double y = 0; y <= kSvgH; y += kGrid) {
        canvas.drawCircle(Offset(x, y), 1.4, dot);
      }
    }

    if (bars.isEmpty && previewStart == null) {
      _text(
        canvas,
        freehand ? 'Drag finger or tap 2 points to draw a line' : "Tap a shape above or '+ Vertical / Horizontal' below",
        const Offset(kSvgW / 2, kSvgH / 2),
        14.5,
        const Color(0xFF8C7863),
      );
    }

    for (final (idx, bar) in bars.indexed) {
      final sel = bar.id == selectedId;
      final a = Offset(bar.x1, bar.y1);
      final b = Offset(bar.x2, bar.y2);
      canvas.drawLine(
        a,
        b,
        Paint()
          ..color = sel ? AppColors.accent : AppColors.woodDark
          ..strokeWidth = 18
          ..strokeCap = StrokeCap.round,
      );
      canvas.drawLine(
        a,
        b,
        Paint()
          ..color = sel ? const Color(0xFFEFB982) : const Color(0xFFD9A875)
          ..strokeWidth = 12
          ..strokeCap = StrokeCap.round,
      );
      final mid = (a + b) / 2;
      canvas.drawRRect(
        RRect.fromRectAndRadius(Rect.fromCenter(center: mid, width: 84, height: 26), const Radius.circular(7)),
        Paint()..color = (bar.hasSize ? AppColors.ink : AppColors.accent).withValues(alpha: 0.96),
      );
      final label = bar.hasSize ? "#${idx + 1}: ${fmtNum(bar.ft)}' ${fmtNum(bar.inch)}\"" : '#${idx + 1}: tap size';
      _text(canvas, label, mid, 12, Colors.white);
    }

    final ps = previewStart;
    final pe = previewEnd;
    if (ps != null && pe != null) {
      final paint = Paint()
        ..color = AppColors.accent.withValues(alpha: 0.75)
        ..strokeWidth = 14
        ..strokeCap = StrokeCap.round;
      final total = (pe - ps).distance;
      if (total > 0) {
        final dir = (pe - ps) / total;
        for (double d = 0; d < total; d += 16) {
          canvas.drawLine(ps + dir * d, ps + dir * math.min(d + 6, total), paint);
        }
      }
      canvas.drawCircle(ps, 8, Paint()..color = AppColors.accent);
    }

    canvas.restore();
  }

  @override
  bool shouldRepaint(covariant CustomPainter oldDelegate) => true;
}

// ---------------- Size prompt sheet ----------------

enum _PromptAction { save, next, delete }

class _PromptResult {
  final _PromptAction action;
  final double ft;
  final double inch;
  const _PromptResult(this.action, [this.ft = 0, this.inch = 0]);
}

class _SizePromptSheet extends StatefulWidget {
  const _SizePromptSheet({
    required this.pieceNo,
    required this.total,
    required this.orientation,
    required this.initialFt,
    required this.initialIn,
    required this.previousNo,
    required this.previous,
    required this.hasNext,
  });

  final int pieceNo;
  final int total;
  final String orientation;
  final double initialFt;
  final double initialIn;
  final int? previousNo;
  final DrawnWoodBar? previous;
  final bool hasNext;

  @override
  State<_SizePromptSheet> createState() => _SizePromptSheetState();
}

class _SizePromptSheetState extends State<_SizePromptSheet> {
  late final _ft = TextEditingController(text: widget.initialFt > 0 ? fmtNum(widget.initialFt) : '');
  late final _in = TextEditingController(text: widget.initialIn > 0 ? fmtNum(widget.initialIn) : '');

  @override
  void dispose() {
    _ft.dispose();
    _in.dispose();
    super.dispose();
  }

  _PromptResult _result(_PromptAction a) {
    final ft = math.max(0.0, double.tryParse(_ft.text) ?? 0);
    final inch = (double.tryParse(_in.text) ?? 0).clamp(0.0, 11.9).toDouble();
    return _PromptResult(a, ft, inch);
  }

  void _preset(double ft, double inch) => Navigator.pop(context, _PromptResult(_PromptAction.save, ft, inch));

  @override
  Widget build(BuildContext context) {
    const quick = [("7'", 7.0, 0.0), ("6' 6\"", 6.0, 6.0), ("5'", 5.0, 0.0), ("4'", 4.0, 0.0), ("3' 6\"", 3.0, 6.0), ("3'", 3.0, 0.0)];
    final prev = widget.previous;

    InputDecoration deco(String label, String hint) => InputDecoration(labelText: label, hintText: hint);
    const fieldStyle = TextStyle(fontSize: 18, fontWeight: FontWeight.w900, color: AppColors.ink);

    return Padding(
      padding: EdgeInsets.only(bottom: MediaQuery.viewInsetsOf(context).bottom),
      child: SafeArea(
        child: Padding(
          padding: const EdgeInsets.fromLTRB(16, 0, 16, 16),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Row(
                children: [
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          'Piece #${widget.pieceNo} of ${widget.total}',
                          style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w900, color: AppColors.woodDark),
                        ),
                        Text(
                          '${widget.orientation} wood bar',
                          style: const TextStyle(fontSize: 12, fontWeight: FontWeight.w600, color: AppColors.muted),
                        ),
                      ],
                    ),
                  ),
                  IconButton.filledTonal(
                    onPressed: () => Navigator.pop(context),
                    icon: const Icon(Icons.close, size: 18),
                    style: IconButton.styleFrom(backgroundColor: AppColors.warm, foregroundColor: AppColors.woodDark),
                  ),
                ],
              ),
              if (prev != null) ...[
                const SizedBox(height: 10),
                OutlinedButton.icon(
                  onPressed: () => _preset(prev.ft, prev.inch),
                  icon: const Icon(Icons.copy, size: 15),
                  label: Text(
                    "Same as Piece #${widget.previousNo} (${fmtNum(prev.ft)}' ${fmtNum(prev.inch)}\")",
                    style: const TextStyle(fontSize: 12.5, fontWeight: FontWeight.w800),
                  ),
                  style: OutlinedButton.styleFrom(
                    foregroundColor: AppColors.accent,
                    backgroundColor: AppColors.softOrange,
                    side: const BorderSide(color: AppColors.softOrangeBorder),
                    minimumSize: const Size(0, 42),
                    shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12)),
                  ),
                ),
              ],
              const SizedBox(height: 12),
              Row(
                children: [
                  Expanded(
                    child: TextField(
                      controller: _ft,
                      autofocus: true,
                      keyboardType: const TextInputType.numberWithOptions(decimal: true),
                      textInputAction: TextInputAction.next,
                      style: fieldStyle,
                      decoration: deco('Feet', 'e.g. 7'),
                    ),
                  ),
                  const SizedBox(width: 10),
                  Expanded(
                    child: TextField(
                      controller: _in,
                      keyboardType: const TextInputType.numberWithOptions(decimal: true),
                      textInputAction: TextInputAction.done,
                      onSubmitted: (_) => Navigator.pop(context, _result(_PromptAction.save)),
                      style: fieldStyle,
                      decoration: deco('Inches', '0'),
                    ),
                  ),
                ],
              ),
              const SizedBox(height: 10),
              Wrap(
                spacing: 6,
                runSpacing: 6,
                children: [
                  for (final q in quick)
                    ActionChip(
                      onPressed: () => _preset(q.$2, q.$3),
                      backgroundColor: AppColors.bg,
                      side: const BorderSide(color: AppColors.border),
                      shape: const StadiumBorder(),
                      label: Text(q.$1, style: const TextStyle(fontWeight: FontWeight.w800, color: AppColors.woodDark)),
                    ),
                ],
              ),
              const SizedBox(height: 14),
              Row(
                children: [
                  IconButton.outlined(
                    onPressed: () => Navigator.pop(context, const _PromptResult(_PromptAction.delete)),
                    icon: const Icon(Icons.delete_outline, color: AppColors.danger),
                    style: IconButton.styleFrom(
                      side: const BorderSide(color: Color(0xFFFECACA)),
                      minimumSize: const Size(46, 46),
                      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12)),
                    ),
                  ),
                  const SizedBox(width: 8),
                  Expanded(
                    child: PillButton(
                      label: 'Done',
                      icon: Icons.check,
                      minHeight: 46,
                      background: Colors.white,
                      foreground: AppColors.woodDark,
                      borderColor: AppColors.woodDark,
                      onPressed: () => Navigator.pop(context, _result(_PromptAction.save)),
                    ),
                  ),
                  if (widget.hasNext) ...[
                    const SizedBox(width: 8),
                    Expanded(
                      child: PillButton(
                        label: 'Next',
                        icon: Icons.arrow_forward,
                        minHeight: 46,
                        onPressed: () => Navigator.pop(context, _result(_PromptAction.next)),
                      ),
                    ),
                  ],
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }
}
