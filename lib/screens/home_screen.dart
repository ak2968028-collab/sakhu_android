import 'package:material_ui/material_ui.dart';
import 'package:provider/provider.dart';

import '../data/shop.dart';
import '../services/timber.dart';
import '../state/app_state.dart';
import '../theme.dart';
import '../widgets/common.dart';

const _woodIcons = <String, (String, IconData)>{
  'u-door': ('U-Door', Icons.door_front_door_outlined),
  'window-frame': ('Window', Icons.window_outlined),
  'sakhu-beams': ('Beams', Icons.layers_outlined),
  'shutters': ('Shutter', Icons.view_agenda_outlined),
};

class HomeScreen extends StatelessWidget {
  const HomeScreen({super.key});

  @override
  Widget build(BuildContext context) {
    final s = context.watch<AppState>();
    final itemCount = s.combinedItems.length;

    return ListView(
      padding: const EdgeInsets.fromLTRB(12, 14, 12, 20),
      children: [
        // Rate card
        Container(
          padding: const EdgeInsets.all(16),
          decoration: BoxDecoration(
            borderRadius: BorderRadius.circular(16),
            gradient: const LinearGradient(colors: [AppColors.woodDark, AppColors.woodMid]),
            boxShadow: const [BoxShadow(color: Color(0x26000000), blurRadius: 8, offset: Offset(0, 3))],
          ),
          child: Row(
            children: [
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    const Text(
                      'DESI SAKHU (SAL) RATE',
                      style: TextStyle(
                        fontSize: 10.5,
                        fontWeight: FontWeight.w800,
                        letterSpacing: 1,
                        color: AppColors.gold,
                      ),
                    ),
                    const SizedBox(height: 2),
                    Text.rich(
                      TextSpan(
                        text: '₹${formatRate(s.rate)} ',
                        style: const TextStyle(fontSize: 26, fontWeight: FontWeight.w900, color: Colors.white),
                        children: const [
                          TextSpan(
                            text: '/ sq.ft',
                            style: TextStyle(fontSize: 12, fontWeight: FontWeight.w500, color: AppColors.gold),
                          ),
                        ],
                      ),
                    ),
                  ],
                ),
              ),
              PillButton(
                label: 'Draw Frame',
                icon: Icons.edit,
                onPressed: () => s.goTo(Tabs.draw),
              ),
            ],
          ),
        ),
        const SizedBox(height: 14),

        // Wood & frames
        AppCard(
          child: Column(
            children: [
              const SectionLabel(
                'Wood & Frames',
                trailing: Text(
                  'Tap to draw',
                  style: TextStyle(fontSize: 11, fontWeight: FontWeight.w700, color: AppColors.accent),
                ),
              ),
              Row(
                children: [
                  for (final item in kWoodCatalog)
                    Expanded(
                      child: _IconTile(
                        icon: _woodIcons[item.id]?.$2 ?? Icons.layers_outlined,
                        label: _woodIcons[item.id]?.$1 ?? item.title,
                        sub: item.defaultSection,
                        onTap: () => s.selectWoodPreset(item.calculatorTab, item.widthIn, item.breadthIn),
                      ),
                    ),
                ],
              ),
            ],
          ),
        ),
        const SizedBox(height: 14),

        // Shop tools
        AppCard(
          child: Column(
            children: [
              const SectionLabel('Shop Tools'),
              Row(
                children: [
                  Expanded(
                    child: _IconTile(
                      icon: Icons.edit,
                      label: 'Draw Frame',
                      iconBg: AppColors.accent,
                      iconColor: Colors.white,
                      onTap: () => s.goTo(Tabs.draw),
                    ),
                  ),
                  Expanded(
                    child: _IconTile(
                      icon: Icons.request_quote,
                      label: 'Quotation',
                      iconBg: AppColors.woodDark,
                      iconColor: Colors.white,
                      badge: itemCount > 0 ? '$itemCount item${itemCount == 1 ? '' : 's'}' : null,
                      onTap: () => s.goTo(Tabs.quote),
                    ),
                  ),
                  Expanded(
                    child: _IconTile(
                      icon: Icons.photo_library_outlined,
                      label: 'Photos',
                      sub: '${s.photos.length}',
                      onTap: () => s.goTo(Tabs.photos),
                    ),
                  ),
                  Expanded(
                    child: _IconTile(
                      icon: Icons.location_on_outlined,
                      label: 'Shop Map',
                      onTap: () => s.goTo(Tabs.map),
                    ),
                  ),
                ],
              ),
            ],
          ),
        ),
        const SizedBox(height: 14),

        // Footer
        const AppCard(
          padding: EdgeInsets.symmetric(horizontal: 16, vertical: 12),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(ShopInfo.name, style: TextStyle(fontWeight: FontWeight.w800, color: AppColors.woodDark, fontSize: 12.5)),
              SizedBox(height: 2),
              Text(ShopInfo.address, style: TextStyle(fontSize: 12, color: AppColors.muted)),
              SizedBox(height: 2),
              Text('GSTIN: ${ShopInfo.gstin}',
                  style: TextStyle(fontSize: 12, fontWeight: FontWeight.w600, color: AppColors.muted)),
            ],
          ),
        ),
      ],
    );
  }
}

class _IconTile extends StatelessWidget {
  const _IconTile({
    required this.icon,
    required this.label,
    required this.onTap,
    this.sub,
    this.badge,
    this.iconBg = AppColors.chip,
    this.iconColor = AppColors.woodDark,
  });

  final IconData icon;
  final String label;
  final String? sub;
  final String? badge;
  final Color iconBg;
  final Color iconColor;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: 3),
      child: Material(
        color: AppColors.bg,
        borderRadius: BorderRadius.circular(16),
        child: InkWell(
          onTap: onTap,
          borderRadius: BorderRadius.circular(16),
          child: Padding(
            padding: const EdgeInsets.symmetric(vertical: 10, horizontal: 4),
            child: Column(
              children: [
                Container(
                  width: 46,
                  height: 46,
                  decoration: BoxDecoration(color: iconBg, borderRadius: BorderRadius.circular(16)),
                  child: Icon(icon, size: 22, color: iconColor),
                ),
                const SizedBox(height: 6),
                Text(
                  label,
                  textAlign: TextAlign.center,
                  maxLines: 2,
                  style: const TextStyle(
                    fontSize: 11.5,
                    height: 1.15,
                    fontWeight: FontWeight.w800,
                    color: AppColors.ink,
                  ),
                ),
                if (sub != null)
                  Text(
                    sub!,
                    style: const TextStyle(fontSize: 10, fontWeight: FontWeight.w600, color: AppColors.muted),
                  ),
                if (badge != null)
                  Container(
                    margin: const EdgeInsets.only(top: 3),
                    padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 1),
                    decoration: BoxDecoration(color: AppColors.accent, borderRadius: BorderRadius.circular(99)),
                    child: Text(
                      badge!,
                      style: const TextStyle(fontSize: 9, fontWeight: FontWeight.w800, color: Colors.white),
                    ),
                  ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
