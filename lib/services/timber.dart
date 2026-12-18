import 'dart:math' as math;

import 'package:intl/intl.dart';

class SummedLength {
  final double rawFt;
  final double rawIn;
  final double normFt;
  final double normIn;
  final double decimalFt;
  const SummedLength(this.rawFt, this.rawIn, this.normFt, this.normIn, this.decimalFt);
}

class TimberCalculation {
  final double cftOne;
  final double cftTotal;
  final double priceOne;
  final double priceTotal;
  const TimberCalculation(this.cftOne, this.cftTotal, this.priceOne, this.priceTotal);
}

/// Sums lengths given as (feet, inches), returning raw totals plus
/// normalized feet + remaining inches and decimal feet.
SummedLength sumFtIn(Iterable<(double ft, double inch)> pieces) {
  double rawFt = 0, rawIn = 0;
  for (final p in pieces) {
    rawFt += math.max(0, p.$1);
    rawIn += math.max(0, p.$2);
  }
  final totalInches = rawFt * 12 + rawIn;
  final normFt = (totalInches / 12).floorToDouble();
  final normIn = double.parse((totalInches - normFt * 12).toStringAsFixed(2));
  return SummedLength(rawFt, rawIn, normFt, normIn, totalInches / 12);
}

/// Standard Indian timber formula:
/// CFT = (Length_ft * Width_in * Breadth_in) / 144 ; Price = CFT * rate
TimberCalculation calculateTimberPrice(
  double lengthFt,
  double widthIn,
  double breadthIn,
  double ratePerCft, {
  int qty = 1,
}) {
  final l = math.max(0.0, lengthFt);
  final w = math.max(0.0, widthIn);
  final b = math.max(0.0, breadthIn);
  final q = math.max(1, qty);
  final r = math.max(0.0, ratePerCft);
  final cftOne = (l * w * b) / 144;
  final cftTotal = cftOne * q;
  return TimberCalculation(cftOne, cftTotal, cftOne * r, cftTotal * r);
}

final _inr2 = NumberFormat('#,##,##0.00', 'en_US');
final _inr0 = NumberFormat('#,##,##0.##', 'en_US');

/// 12,34,567.00 style (Indian grouping, 2 decimals).
String formatINR(num amount) => _inr2.format(amount);

/// Indian grouping without forced decimals (for the rate badge).
String formatRate(num amount) => _inr0.format(amount);

/// Prints numbers the way JS does: 7 -> "7", 3.5 -> "3.5".
String fmtNum(num v) {
  if (v == v.roundToDouble()) return v.toInt().toString();
  var s = v.toStringAsFixed(3);
  s = s.replaceFirst(RegExp(r'0+$'), '');
  return s.endsWith('.') ? s.substring(0, s.length - 1) : s;
}

double round2(double v) => (v * 100).roundToDouble() / 100;
