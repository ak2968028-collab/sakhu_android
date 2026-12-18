import 'package:flutter/foundation.dart';
import 'package:flutter/gestures.dart';
import 'package:material_ui/material_ui.dart';
import 'package:flutter/services.dart';
import 'package:provider/provider.dart';
import 'package:url_launcher/url_launcher.dart';
import 'package:webview_flutter/webview_flutter.dart';

import '../data/shop.dart';
import '../services/timber.dart';
import '../state/app_state.dart';
import '../theme.dart';
import '../widgets/common.dart';

class LocationScreen extends StatefulWidget {
  const LocationScreen({super.key});

  @override
  State<LocationScreen> createState() => _LocationScreenState();
}

class _LocationScreenState extends State<LocationScreen> {
  WebViewController? _map;

  @override
  Widget build(BuildContext context) {
    // Only start loading the map the first time this tab is opened.
    final visible = context.select<AppState, bool>((s) => s.tabIndex == Tabs.map);
    if (visible && _map == null) {
      _map = WebViewController()
        ..setJavaScriptMode(JavaScriptMode.unrestricted)
        ..setBackgroundColor(Colors.white)
        ..loadRequest(Uri.parse(ShopInfo.mapsEmbedUrl));
    }

    return ListView(
      padding: const EdgeInsets.fromLTRB(12, 14, 12, 24),
      children: [
        const Row(
          children: [
            Expanded(
              child: Text(
                'Shop Location',
                style: TextStyle(fontSize: 19, fontWeight: FontWeight.w900, color: AppColors.woodDark),
              ),
            ),
            Text(
              'GSTIN: ${ShopInfo.gstin}',
              style: TextStyle(fontSize: 11.5, fontWeight: FontWeight.w600, color: AppColors.muted),
            ),
          ],
        ),
        const SizedBox(height: 12),
        AppCard(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              const Text(
                ShopInfo.name,
                style: TextStyle(fontSize: 15, fontWeight: FontWeight.w900, color: AppColors.woodDark),
              ),
              const SizedBox(height: 10),
              const _InfoLine(icon: Icons.location_on_outlined, text: ShopInfo.address),
              if (ShopInfo.phone.isNotEmpty)
                InkWell(
                  onTap: () => launchUrl(Uri.parse('tel:${ShopInfo.phone.replaceAll(RegExp(r'\s+'), '')}')),
                  child: const _InfoLine(icon: Icons.phone_outlined, text: ShopInfo.phone, link: true),
                ),
              const _InfoLine(icon: Icons.schedule, text: ShopInfo.hours),
              _InfoLine(
                icon: Icons.currency_rupee,
                text: '₹${formatRate(ShopInfo.ratePerUnit)} / sq.ft (Desi Sakhu)',
              ),
              const SizedBox(height: 6),
              PillButton(
                label: 'Open in Google Maps',
                icon: Icons.directions,
                minHeight: 44,
                onPressed: () => launchUrl(Uri.parse(ShopInfo.mapsOpenUrl), mode: LaunchMode.externalApplication),
              ),
            ],
          ),
        ),
        const SizedBox(height: 12),
        AppCard(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              const Row(children: [
                Icon(Icons.account_balance_outlined, size: 18, color: AppColors.accent),
                SizedBox(width: 6),
                Text('Bank Details', style: TextStyle(fontSize: 14, fontWeight: FontWeight.w800, color: AppColors.woodDark)),
                Spacer(),
                Text('Tap to copy', style: TextStyle(fontSize: 10.5, color: AppColors.muted)),
              ]),
              const SizedBox(height: 6),
              _bankLine(context, 'A/C No:', BankDetails.accountNumber),
              _bankLine(context, 'IFSC:', BankDetails.ifscCode),
              _bankLine(context, 'Name:', BankDetails.accountName),
              _bankLine(context, 'Branch:', BankDetails.branchAddress),
            ],
          ),
        ),
        const SizedBox(height: 12),
        AppCard(
          padding: const EdgeInsets.all(6),
          child: ClipRRect(
            borderRadius: BorderRadius.circular(12),
            child: SizedBox(
              height: 320,
              child: _map == null
                  ? const Center(child: CircularProgressIndicator())
                  : WebViewWidget(
                      controller: _map!,
                      gestureRecognizers: {Factory<EagerGestureRecognizer>(EagerGestureRecognizer.new)},
                    ),
            ),
          ),
        ),
      ],
    );
  }

  Widget _bankLine(BuildContext context, String label, String value) {
    return InkWell(
      borderRadius: BorderRadius.circular(6),
      onTap: () async {
        await Clipboard.setData(ClipboardData(text: value));
        if (context.mounted) showToast(context, '$label copied');
      },
      child: Padding(
        padding: const EdgeInsets.symmetric(vertical: 4),
        child: Text.rich(
          TextSpan(
            text: '$label ',
            style: const TextStyle(fontWeight: FontWeight.w800, color: AppColors.ink, fontSize: 12.5),
            children: [
              TextSpan(text: value, style: const TextStyle(fontWeight: FontWeight.w400, color: AppColors.muted)),
            ],
          ),
        ),
      ),
    );
  }
}

class _InfoLine extends StatelessWidget {
  const _InfoLine({required this.icon, required this.text, this.link = false});
  final IconData icon;
  final String text;
  final bool link;

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.only(bottom: 8),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Icon(icon, size: 17, color: AppColors.accent),
          const SizedBox(width: 10),
          Expanded(
            child: Text(
              text,
              style: TextStyle(
                fontSize: 13,
                color: link ? AppColors.accent : AppColors.muted,
                fontWeight: link ? FontWeight.w700 : FontWeight.w400,
              ),
            ),
          ),
        ],
      ),
    );
  }
}
