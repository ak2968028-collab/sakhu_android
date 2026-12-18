import 'package:material_ui/material_ui.dart';
import 'package:flutter/services.dart';
import 'package:provider/provider.dart';

import 'data/shop.dart';
import 'screens/shell.dart';
import 'state/app_state.dart';
import 'theme.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  await SystemChrome.setPreferredOrientations([DeviceOrientation.portraitUp]);
  final photos = await _loadPhotos();
  runApp(
    ChangeNotifierProvider(
      create: (_) => AppState(photos: photos),
      child: const SakhuApp(),
    ),
  );
}

/// Shop photos + every image bundled under assets/catalogue/.
Future<List<ShopPhoto>> _loadPhotos() async {
  try {
    final manifest = await AssetManifest.loadFromAssetBundle(rootBundle);
    final files = manifest
        .listAssets()
        .where((a) => a.startsWith('assets/catalogue/'))
        .where((a) => RegExp(r'\.(jpe?g|png|webp)$', caseSensitive: false).hasMatch(a))
        .toList()
      ..sort();
    return [
      ...kShopPhotos,
      for (final f in files) ShopPhoto(f, formatPhotoCaption(f.split('/').last), 'Timber'),
    ];
  } catch (_) {
    return kShopPhotos;
  }
}

class SakhuApp extends StatelessWidget {
  const SakhuApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Sakhu Wood',
      debugShowCheckedModeBanner: false,
      theme: buildTheme(),
      home: const AppShell(),
    );
  }
}
