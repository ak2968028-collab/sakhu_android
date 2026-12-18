import 'package:material_ui/material_ui.dart';
import 'package:provider/provider.dart';

import '../data/shop.dart';
import '../services/timber.dart';
import '../state/app_state.dart';
import '../theme.dart';
import 'draw_screen.dart';
import 'home_screen.dart';
import 'location_screen.dart';
import 'photos_screen.dart';
import 'quotation_screen.dart';

class AppShell extends StatelessWidget {
  const AppShell({super.key});

  @override
  Widget build(BuildContext context) {
    final s = context.watch<AppState>();
    final isHome = s.tabIndex == Tabs.home;
    final itemCount = s.combinedItems.length;

    return PopScope(
      canPop: isHome,
      onPopInvokedWithResult: (didPop, _) {
        if (!didPop) s.goTo(Tabs.home);
      },
      child: Scaffold(
        appBar: AppBar(
          automaticallyImplyLeading: false,
          titleSpacing: 12,
          toolbarHeight: 60,
          shape: const Border(bottom: BorderSide(color: AppColors.border)),
          title: Row(
            children: [
              if (!isHome)
                InkWell(
                  onTap: () => s.goTo(Tabs.home),
                  borderRadius: BorderRadius.circular(12),
                  child: Container(
                    width: 38,
                    height: 38,
                    decoration: BoxDecoration(
                      color: Colors.white,
                      borderRadius: BorderRadius.circular(12),
                      border: Border.all(color: AppColors.border),
                    ),
                    child: const Icon(Icons.arrow_back, size: 18, color: AppColors.woodDark),
                  ),
                )
              else
                Container(
                  width: 38,
                  height: 38,
                  alignment: Alignment.center,
                  decoration: BoxDecoration(
                    borderRadius: BorderRadius.circular(12),
                    gradient: const LinearGradient(
                      begin: Alignment.topLeft,
                      end: Alignment.bottomRight,
                      colors: [AppColors.woodDark, AppColors.woodLight],
                    ),
                  ),
                  child: const Text(
                    'SW',
                    style: TextStyle(
                      color: Colors.white,
                      fontSize: 12,
                      fontWeight: FontWeight.w900,
                      letterSpacing: 1,
                    ),
                  ),
                ),
              const SizedBox(width: 10),
              const Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    Text(
                      ShopInfo.name,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: TextStyle(fontSize: 13, fontWeight: FontWeight.w900, color: AppColors.ink),
                    ),
                    Text(
                      'Desi Sakhu • Doors & Windows',
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: TextStyle(fontSize: 10.5, fontWeight: FontWeight.w500, color: AppColors.muted),
                    ),
                  ],
                ),
              ),
            ],
          ),
          actions: [
            Container(
              margin: const EdgeInsets.only(right: 12),
              padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 5),
              decoration: BoxDecoration(
                color: AppColors.woodDark,
                borderRadius: BorderRadius.circular(99),
              ),
              child: Text(
                '₹${formatRate(s.rate)}/sq.ft',
                style: const TextStyle(fontSize: 11, fontWeight: FontWeight.w800, color: AppColors.peach),
              ),
            ),
          ],
        ),
        body: IndexedStack(
          index: s.tabIndex,
          children: const [
            HomeScreen(),
            DrawScreen(),
            QuotationScreen(),
            PhotosScreen(),
            LocationScreen(),
          ],
        ),
        bottomNavigationBar: NavigationBar(
          selectedIndex: s.tabIndex,
          onDestinationSelected: s.goTo,
          destinations: [
            const NavigationDestination(icon: Icon(Icons.home_outlined), selectedIcon: Icon(Icons.home), label: 'Home'),
            const NavigationDestination(icon: Icon(Icons.edit_outlined), selectedIcon: Icon(Icons.edit), label: 'Draw'),
            NavigationDestination(
              icon: Badge(
                isLabelVisible: itemCount > 0,
                backgroundColor: AppColors.accent,
                label: Text('$itemCount'),
                child: const Icon(Icons.request_quote_outlined),
              ),
              selectedIcon: Badge(
                isLabelVisible: itemCount > 0,
                backgroundColor: AppColors.accent,
                label: Text('$itemCount'),
                child: const Icon(Icons.request_quote),
              ),
              label: 'Quote',
            ),
            const NavigationDestination(icon: Icon(Icons.photo_library_outlined), selectedIcon: Icon(Icons.photo_library), label: 'Photos'),
            const NavigationDestination(icon: Icon(Icons.location_on_outlined), selectedIcon: Icon(Icons.location_on), label: 'Map'),
          ],
        ),
      ),
    );
  }
}
