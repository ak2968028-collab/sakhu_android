class DrawnWoodBar {
  final String id;
  final double x1, y1, x2, y2;
  final double ft;
  final double inch;
  final String? label;

  const DrawnWoodBar({
    required this.id,
    required this.x1,
    required this.y1,
    required this.x2,
    required this.y2,
    required this.ft,
    required this.inch,
    this.label,
  });

  bool get hasSize => ft > 0 || inch > 0;

  DrawnWoodBar copyWith({String? id, double? ft, double? inch}) => DrawnWoodBar(
        id: id ?? this.id,
        x1: x1,
        y1: y1,
        x2: x2,
        y2: y2,
        ft: ft ?? this.ft,
        inch: inch ?? this.inch,
        label: label,
      );
}

class LiveFrameData {
  final String title;
  final String sizeSummary;
  final String sectionLabel;
  final int qty;
  final double unitPrice;
  final double totalPrice;
  final List<DrawnWoodBar> bars;
  final bool hasValidLength;

  const LiveFrameData({
    required this.title,
    required this.sizeSummary,
    required this.sectionLabel,
    required this.qty,
    required this.unitPrice,
    required this.totalPrice,
    required this.bars,
    required this.hasValidLength,
  });
}

class QuotationItem {
  final String id;
  final String description;
  final String sizeLine;
  final String sectionLabel;
  final int qty;
  final double unitPrice;
  final String? widthLabel;
  final String? heightLabel;
  final List<DrawnWoodBar>? bars;
  final bool isLive;

  const QuotationItem({
    this.id = '',
    required this.description,
    required this.sizeLine,
    required this.sectionLabel,
    required this.qty,
    required this.unitPrice,
    this.widthLabel,
    this.heightLabel,
    this.bars,
    this.isLive = false,
  });

  double get amount => unitPrice * qty;

  QuotationItem copyWith({
    String? id,
    String? description,
    String? sizeLine,
    String? sectionLabel,
    int? qty,
    double? unitPrice,
    bool? isLive,
  }) =>
      QuotationItem(
        id: id ?? this.id,
        description: description ?? this.description,
        sizeLine: sizeLine ?? this.sizeLine,
        sectionLabel: sectionLabel ?? this.sectionLabel,
        qty: qty ?? this.qty,
        unitPrice: unitPrice ?? this.unitPrice,
        widthLabel: widthLabel,
        heightLabel: heightLabel,
        bars: bars,
        isLive: isLive ?? this.isLive,
      );
}
