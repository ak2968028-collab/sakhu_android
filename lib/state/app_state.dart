import 'package:flutter/foundation.dart';

import '../data/shop.dart';
import '../models/models.dart';

class PresetSection {
  final double widthIn;
  final double breadthIn;
  final int nonce;
  const PresetSection(this.widthIn, this.breadthIn, this.nonce);
}

/// Tab indexes for the bottom navigation.
class Tabs {
  static const home = 0, draw = 1, quote = 2, photos = 3, map = 4;
}

const _liveId = 'live-current-frame';

/// Port of the web app's QuotationContext + navigation state.
class AppState extends ChangeNotifier {
  AppState({this.photos = const []});

  final List<ShopPhoto> photos;

  // ---- Navigation ----
  int tabIndex = Tabs.home;
  void goTo(int index) {
    if (tabIndex == index) return;
    tabIndex = index;
    notifyListeners();
  }

  // ---- Rate ----
  double rate = ShopInfo.ratePerUnit;
  void setRate(double value) {
    if (value == rate) return;
    rate = value;
    notifyListeners();
  }

  // ---- Draw tab + presets ----
  DrawTab activeDrawTab = DrawTab.draw;
  void setActiveDrawTab(DrawTab tab) {
    activeDrawTab = tab;
    notifyListeners();
  }

  PresetSection? presetSection;
  void selectWoodPreset(DrawTab tab, double widthIn, double breadthIn) {
    activeDrawTab = tab;
    presetSection = PresetSection(widthIn, breadthIn, DateTime.now().microsecondsSinceEpoch);
    tabIndex = Tabs.draw;
    notifyListeners();
  }

  // ---- Quotation items ----
  final List<QuotationItem> _saved = [];
  LiveFrameData? _liveFrame;
  bool _showLive = false;
  int _seq = 0;

  String _newId() => 'saved-${DateTime.now().microsecondsSinceEpoch}-${_seq++}';

  List<QuotationItem> get combinedItems {
    final list = [..._saved];
    final live = _liveFrame;
    if (_showLive && live != null && live.hasValidLength) {
      list.add(QuotationItem(
        id: _liveId,
        description: live.title,
        sizeLine: live.sizeSummary,
        sectionLabel: live.sectionLabel,
        qty: live.qty,
        unitPrice: live.unitPrice,
        bars: live.bars,
        isLive: true,
      ));
    }
    return list;
  }

  double get grandTotal => combinedItems.fold(0.0, (sum, i) => sum + i.amount);

  void setLiveFrameData(LiveFrameData data, bool userInteracted) {
    _liveFrame = data;
    if (userInteracted) _showLive = true;
    notifyListeners();
  }

  void saveCurrentFrame(LiveFrameData data) {
    if (!data.hasValidLength) return;
    _saved.add(QuotationItem(
      id: _newId(),
      description: data.title,
      sizeLine: data.sizeSummary,
      sectionLabel: data.sectionLabel,
      qty: data.qty,
      unitPrice: data.unitPrice,
      bars: data.bars,
    ));
    _showLive = false;
    notifyListeners();
  }

  void addQuotationItem(QuotationItem item) {
    _saved.add(item.copyWith(id: _newId(), isLive: false));
    notifyListeners();
  }

  void removeQuotationItem(String id) {
    if (id == _liveId) {
      _showLive = false;
    } else {
      _saved.removeWhere((x) => x.id == id);
    }
    notifyListeners();
  }

  void updateQuotationItem(String id, {int? qty, double? unitPrice}) {
    if (id == _liveId) {
      final live = _liveFrame;
      if (live != null) {
        // Editing the live row freezes it into a saved row.
        _saved.add(QuotationItem(
          id: _newId(),
          description: live.title,
          sizeLine: live.sizeSummary,
          sectionLabel: live.sectionLabel,
          qty: qty ?? live.qty,
          unitPrice: unitPrice ?? live.unitPrice,
          bars: live.bars,
        ));
        _showLive = false;
        notifyListeners();
      }
      return;
    }
    final idx = _saved.indexWhere((x) => x.id == id);
    if (idx < 0) return;
    _saved[idx] = _saved[idx].copyWith(qty: qty, unitPrice: unitPrice);
    notifyListeners();
  }

  void clearQuotation() {
    _saved.clear();
    _showLive = false;
    notifyListeners();
  }

  // ---- Customer & quotation info (kept across tabs) ----
  String quotationNo = '';
  String quotationDate = '';
  String customerName = '';
  String customerPhone = '';
  String customerAddress = '';
}
