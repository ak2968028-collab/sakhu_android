class WoodSectionPreset {
  final String label;
  final double widthIn;
  final double breadthIn;
  const WoodSectionPreset(this.label, this.widthIn, this.breadthIn);
}

enum DrawTab { draw, single }

class WoodProduct {
  final String id;
  final String title;
  final String subtitle;
  final String description;
  final DrawTab calculatorTab;
  final String defaultSection;
  final double widthIn;
  final double breadthIn;

  const WoodProduct({
    required this.id,
    required this.title,
    required this.subtitle,
    required this.description,
    required this.calculatorTab,
    required this.defaultSection,
    required this.widthIn,
    required this.breadthIn,
  });
}

class ShopPhoto {
  final String asset;
  final String caption;
  final String category;
  const ShopPhoto(this.asset, this.caption, this.category);
}

const List<WoodSectionPreset> kCommonWoodSections = [
  WoodSectionPreset('5" × 3" — Standard Door Frame', 5, 3),
  WoodSectionPreset('4" × 3" — Room Door / Window Frame', 4, 3),
  WoodSectionPreset('6" × 3" — Heavy Main Door Frame', 6, 3),
  WoodSectionPreset('9" × 6" — Heavy Chaukhat / Beam', 9, 6),
  WoodSectionPreset('5" × 2.5" — Window / Partition', 5, 2.5),
  WoodSectionPreset('4" × 2.5" — Light Window / Ventilator', 4, 2.5),
];

class BankDetails {
  static const accountNumber = '750220110000019';
  static const ifscCode = 'BKID0007502';
  static const accountName = 'Mohd Ilayas Suhail Alam';
  static const branchAddress = 'Bahramghat Branch Distt Barabanki UP 225201';
}

class ShopInfo {
  static const name = 'M/S MOHD. ILIYAS SUHAIL ALAM';
  static const gstin = '09AAPFM7234D1Z3';
  static const tagline = 'Original Desi Sakhu (Sal) • Doors, Windows & Chaukhat';
  static const double ratePerUnit = 4500;
  static const mapsEmbedUrl =
      'https://maps.google.com/maps?q=Bahramghat%20Ganeshpur%2C%20Ramnagar%2C%20Barabanki%2C%20Uttar%20Pradesh%20225201&t=&z=15&ie=UTF8&iwloc=&output=embed';
  static const mapsOpenUrl =
      'https://www.google.com/maps/search/?api=1&query=Bahramghat%20Ganeshpur%2C%20Ramnagar%2C%20Barabanki%2C%20Uttar%20Pradesh%20225201';
  static const address = 'Bahramghat Ganeshpur, Ramnagar, Barabanki, Uttar Pradesh - 225201';
  static const phone = '';
  static const hours = 'Open Daily • Timber Yard & Frame Workshop';
}

const List<WoodProduct> kWoodCatalog = [
  WoodProduct(
    id: 'u-door',
    title: 'U-Type Door Frame (Chaukhat)',
    subtitle: '3-Piece or Custom Drawn Frame',
    description:
        'Opposite U-shape Desi Sakhu door frame. Draw your door layout and choose your common wood size (e.g. 5" × 3" or 6" × 3").',
    calculatorTab: DrawTab.draw,
    defaultSection: '5" × 3"',
    widthIn: 5,
    breadthIn: 3,
  ),
  WoodProduct(
    id: 'window-frame',
    title: 'Sakhu Window Frames (Khidki)',
    subtitle: 'Box Frame + Mullions / Bars',
    description:
        'Heavy-duty Desi Sakhu window chaukhat. Sketch your window with center bars and set its common wood size (e.g. 4" × 3").',
    calculatorTab: DrawTab.draw,
    defaultSection: '4" × 3"',
    widthIn: 4,
    breadthIn: 3,
  ),
  WoodProduct(
    id: 'sakhu-beams',
    title: 'Desi Sakhu Beams & Battens',
    subtitle: 'Custom Cut Timber Logs & Patti',
    description:
        'Seasoned Desi Sakhu (Sal) wood cut to exact length, width, and thickness at ₹4,500 rate.',
    calculatorTab: DrawTab.single,
    defaultSection: '5" × 3"',
    widthIn: 5,
    breadthIn: 3,
  ),
  WoodProduct(
    id: 'shutters',
    title: 'Door & Window Shutters (Palla)',
    subtitle: 'Solid Wood Panels & Planks',
    description:
        'Matching Desi Sakhu door shutters, window panels, and custom joinery crafted in our workshop.',
    calculatorTab: DrawTab.draw,
    defaultSection: '6" × 3"',
    widthIn: 6,
    breadthIn: 3,
  ),
];

/// Fixed shop photos (assets/photos/). Catalogue photos are discovered at
/// startup from assets/catalogue/ — just drop new JPGs there and rebuild.
const List<ShopPhoto> kShopPhotos = [
  ShopPhoto(
    'assets/photos/shop-signboard.jpg',
    'M/S MOHD. ILIYAS SUHAIL ALAM — Bahramghat Ganeshpur, Barabanki',
    'Shop',
  ),
];

String formatPhotoCaption(String filename) {
  final base = filename.replaceFirst(RegExp(r'\.[^.]+$'), '');
  if (RegExp(r'^IMG_\d+_\d+$', caseSensitive: false).hasMatch(base) ||
      RegExp(r'^FB_IMG_', caseSensitive: false).hasMatch(base) ||
      RegExp(r'^Screenshot_', caseSensitive: false).hasMatch(base) ||
      RegExp(r'^[a-f0-9]{16,}$', caseSensitive: false).hasMatch(base)) {
    return 'Desi Sakhu Wood & Door Work';
  }
  return base
      .replaceAll(RegExp(r'[-_]+'), ' ')
      .replaceAllMapped(RegExp(r'\b\w'), (m) => m.group(0)!.toUpperCase());
}
