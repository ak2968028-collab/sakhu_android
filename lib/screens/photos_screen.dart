import 'package:material_ui/material_ui.dart';
import 'package:provider/provider.dart';

import '../data/shop.dart';
import '../state/app_state.dart';
import '../theme.dart';
import '../widgets/common.dart';

const _pageSize = 12;

class PhotosScreen extends StatefulWidget {
  const PhotosScreen({super.key});

  @override
  State<PhotosScreen> createState() => _PhotosScreenState();
}

class _PhotosScreenState extends State<PhotosScreen> {
  int _visible = _pageSize;

  @override
  Widget build(BuildContext context) {
    final photos = context.select<AppState, List<ShopPhoto>>((s) => s.photos);
    final visible = photos.take(_visible).toList();
    final remaining = (photos.length - _visible).clamp(0, photos.length);

    return CustomScrollView(
      slivers: [
        SliverPadding(
          padding: const EdgeInsets.fromLTRB(14, 16, 14, 10),
          sliver: SliverToBoxAdapter(
            child: Row(
              children: [
                Expanded(
                  child: Text(
                    'Wood Catalogue (${photos.length})',
                    style: const TextStyle(fontSize: 19, fontWeight: FontWeight.w900, color: AppColors.woodDark),
                  ),
                ),
                const Text(
                  'Tap photo to zoom',
                  style: TextStyle(fontSize: 11, fontWeight: FontWeight.w600, color: AppColors.muted),
                ),
              ],
            ),
          ),
        ),
        if (photos.isEmpty)
          const SliverToBoxAdapter(
            child: Padding(
              padding: EdgeInsets.all(14),
              child: AppCard(
                padding: EdgeInsets.all(28),
                child: Column(children: [
                  Icon(Icons.photo_library_outlined, size: 40, color: AppColors.woodLight),
                  SizedBox(height: 10),
                  Text('Shop Photos Coming Soon',
                      style: TextStyle(fontSize: 17, fontWeight: FontWeight.w800, color: AppColors.woodDark)),
                ]),
              ),
            ),
          )
        else
          SliverPadding(
            padding: const EdgeInsets.symmetric(horizontal: 12),
            sliver: SliverGrid.builder(
              gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
                crossAxisCount: 2,
                mainAxisSpacing: 10,
                crossAxisSpacing: 10,
                childAspectRatio: 0.98,
              ),
              itemCount: visible.length,
              itemBuilder: (context, i) => _PhotoTile(
                photo: visible[i],
                onTap: () => Navigator.of(context).push(MaterialPageRoute(
                  builder: (_) => _PhotoViewer(photos: photos, initialIndex: i),
                )),
              ),
            ),
          ),
        if (remaining > 0)
          SliverPadding(
            padding: const EdgeInsets.fromLTRB(12, 16, 12, 24),
            sliver: SliverToBoxAdapter(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  PillButton(
                    label: 'Load More Photos ($remaining left)',
                    icon: Icons.expand_more,
                    minHeight: 48,
                    onPressed: () => setState(() => _visible += _pageSize),
                  ),
                  const SizedBox(height: 8),
                  PillButton(
                    label: 'Show All ${photos.length}',
                    icon: Icons.grid_view,
                    minHeight: 48,
                    background: Colors.white,
                    foreground: AppColors.woodDark,
                    borderColor: AppColors.border,
                    onPressed: () => setState(() => _visible = photos.length),
                  ),
                ],
              ),
            ),
          )
        else
          const SliverToBoxAdapter(child: SizedBox(height: 24)),
      ],
    );
  }
}

class _PhotoTile extends StatelessWidget {
  const _PhotoTile({required this.photo, required this.onTap});
  final ShopPhoto photo;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final dpr = MediaQuery.devicePixelRatioOf(context);
    return Material(
      color: Colors.white,
      borderRadius: BorderRadius.circular(12),
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: onTap,
        child: Container(
          decoration: BoxDecoration(
            borderRadius: BorderRadius.circular(12),
            border: Border.all(color: AppColors.border),
          ),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Expanded(
                child: Hero(
                  tag: photo.asset,
                  child: Image.asset(
                    photo.asset,
                    fit: BoxFit.cover,
                    cacheWidth: (220 * dpr).round(),
                    errorBuilder: (_, _, _) => Container(color: AppColors.warm),
                  ),
                ),
              ),
              Padding(
                padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 8),
                child: Text(
                  photo.caption,
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: const TextStyle(fontSize: 11.5, fontWeight: FontWeight.w500, color: AppColors.muted),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _PhotoViewer extends StatefulWidget {
  const _PhotoViewer({required this.photos, required this.initialIndex});
  final List<ShopPhoto> photos;
  final int initialIndex;

  @override
  State<_PhotoViewer> createState() => _PhotoViewerState();
}

class _PhotoViewerState extends State<_PhotoViewer> {
  late final _page = PageController(initialPage: widget.initialIndex);
  late int _index = widget.initialIndex;

  @override
  void dispose() {
    _page.dispose();
    super.dispose();
  }

  void _go(int delta) {
    final n = widget.photos.length;
    final next = (_index + delta + n) % n;
    _page.jumpToPage(next);
  }

  @override
  Widget build(BuildContext context) {
    final photo = widget.photos[_index];
    return Scaffold(
      backgroundColor: Colors.black,
      appBar: AppBar(
        backgroundColor: Colors.black,
        foregroundColor: Colors.white,
        title: Text('${_index + 1} / ${widget.photos.length}', style: const TextStyle(fontSize: 15)),
      ),
      body: Column(
        children: [
          Expanded(
            child: PageView.builder(
              controller: _page,
              itemCount: widget.photos.length,
              onPageChanged: (i) => setState(() => _index = i),
              itemBuilder: (_, i) => InteractiveViewer(
                maxScale: 5,
                child: Center(
                  child: Hero(
                    tag: widget.photos[i].asset,
                    child: Image.asset(widget.photos[i].asset, fit: BoxFit.contain),
                  ),
                ),
              ),
            ),
          ),
          SafeArea(
            top: false,
            child: Padding(
              padding: const EdgeInsets.fromLTRB(16, 10, 16, 14),
              child: Column(
                children: [
                  Text(
                    photo.caption,
                    textAlign: TextAlign.center,
                    style: const TextStyle(fontSize: 13, color: AppColors.gold),
                  ),
                  const SizedBox(height: 12),
                  Row(
                    mainAxisAlignment: MainAxisAlignment.center,
                    children: [
                      _navButton(Icons.chevron_left, 'Prev', () => _go(-1)),
                      const SizedBox(width: 16),
                      _navButton(Icons.chevron_right, 'Next', () => _go(1), iconAfter: true),
                    ],
                  ),
                ],
              ),
            ),
          ),
        ],
      ),
    );
  }

  Widget _navButton(IconData icon, String label, VoidCallback onTap, {bool iconAfter = false}) {
    return FilledButton(
      onPressed: onTap,
      style: FilledButton.styleFrom(
        backgroundColor: Colors.white.withValues(alpha: 0.15),
        foregroundColor: Colors.white,
        minimumSize: const Size(110, 46),
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12)),
      ),
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          if (!iconAfter) Icon(icon, size: 20),
          Text(label, style: const TextStyle(fontWeight: FontWeight.w800)),
          if (iconAfter) Icon(icon, size: 20),
        ],
      ),
    );
  }
}
