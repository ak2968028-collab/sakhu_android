import 'package:material_ui/material_ui.dart';
import 'package:flutter/services.dart';

import '../services/timber.dart';
import '../theme.dart';

/// White rounded card with the warm border used everywhere in the web app.
class AppCard extends StatelessWidget {
  const AppCard({
    super.key,
    required this.child,
    this.padding = const EdgeInsets.all(14),
    this.color = Colors.white,
  });

  final Widget child;
  final EdgeInsets padding;
  final Color color;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: padding,
      decoration: BoxDecoration(
        color: color,
        borderRadius: BorderRadius.circular(16),
        border: Border.all(color: AppColors.border),
        boxShadow: const [
          BoxShadow(color: Color(0x0F000000), blurRadius: 4, offset: Offset(0, 1)),
        ],
      ),
      child: child,
    );
  }
}

class SectionLabel extends StatelessWidget {
  const SectionLabel(this.text, {super.key, this.trailing});
  final String text;
  final Widget? trailing;

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.only(bottom: 10, left: 2, right: 2),
      child: Row(
        children: [
          Expanded(
            child: Text(
              text.toUpperCase(),
              style: const TextStyle(
                fontSize: 12,
                fontWeight: FontWeight.w800,
                letterSpacing: 0.8,
                color: AppColors.woodDark,
              ),
            ),
          ),
          ?trailing,
        ],
      ),
    );
  }
}

/// Numeric input that keeps its own text while focused (so typing "0.2"
/// is not overwritten mid-way), and re-syncs to [value] when unfocused.
class NumField extends StatefulWidget {
  const NumField({
    super.key,
    this.label,
    this.hint,
    required this.value,
    required this.onChanged,
    this.integer = false,
    this.textAlign = TextAlign.start,
    this.dense = false,
    this.fontSize = 16,
  });

  final String? label;
  final String? hint;
  final num value;
  final ValueChanged<String> onChanged;
  final bool integer;
  final TextAlign textAlign;
  final bool dense;
  final double fontSize;

  @override
  State<NumField> createState() => _NumFieldState();
}

class _NumFieldState extends State<NumField> {
  late final TextEditingController _c = TextEditingController(text: fmtNum(widget.value));
  final FocusNode _focus = FocusNode();

  @override
  void initState() {
    super.initState();
    _focus.addListener(() {
      if (!_focus.hasFocus) _syncText();
    });
  }

  void _syncText() {
    final parsed = double.tryParse(_c.text);
    if (parsed != widget.value.toDouble()) {
      _c.text = fmtNum(widget.value);
    }
  }

  @override
  void didUpdateWidget(covariant NumField oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (!_focus.hasFocus) _syncText();
  }

  @override
  void dispose() {
    _c.dispose();
    _focus.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final field = TextField(
      controller: _c,
      focusNode: _focus,
      textAlign: widget.textAlign,
      keyboardType: TextInputType.numberWithOptions(decimal: !widget.integer),
      inputFormatters: [
        FilteringTextInputFormatter.allow(widget.integer ? RegExp(r'[0-9]') : RegExp(r'[0-9.]')),
      ],
      onChanged: widget.onChanged,
      onTapOutside: (_) => _focus.unfocus(),
      style: TextStyle(
        fontSize: widget.fontSize,
        fontWeight: FontWeight.w700,
        color: AppColors.ink,
      ),
      decoration: InputDecoration(
        hintText: widget.hint,
        contentPadding: widget.dense
            ? const EdgeInsets.symmetric(horizontal: 6, vertical: 8)
            : const EdgeInsets.symmetric(horizontal: 12, vertical: 12),
      ),
    );
    if (widget.label == null) return field;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      mainAxisSize: MainAxisSize.min,
      children: [
        Text(
          widget.label!,
          style: const TextStyle(fontSize: 12, fontWeight: FontWeight.w600, color: AppColors.muted),
        ),
        const SizedBox(height: 4),
        field,
      ],
    );
  }
}

double parseOr(String s, double fallback) => double.tryParse(s) ?? fallback;

/// Compact filled button with icon, used in toolbars.
class PillButton extends StatelessWidget {
  const PillButton({
    super.key,
    required this.label,
    required this.icon,
    required this.onPressed,
    this.background = AppColors.accent,
    this.foreground = Colors.white,
    this.borderColor,
    this.minHeight = 42,
  });

  final String label;
  final IconData icon;
  final VoidCallback? onPressed;
  final Color background;
  final Color foreground;
  final Color? borderColor;
  final double minHeight;

  @override
  Widget build(BuildContext context) {
    return FilledButton.icon(
      onPressed: onPressed,
      icon: Icon(icon, size: 16),
      label: Text(label, style: const TextStyle(fontSize: 12.5, fontWeight: FontWeight.w700)),
      style: FilledButton.styleFrom(
        backgroundColor: background,
        foregroundColor: foreground,
        disabledBackgroundColor: background.withValues(alpha: 0.45),
        disabledForegroundColor: foreground.withValues(alpha: 0.8),
        minimumSize: Size(0, minHeight),
        padding: const EdgeInsets.symmetric(horizontal: 12),
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(12),
          side: borderColor == null ? BorderSide.none : BorderSide(color: borderColor!),
        ),
      ),
    );
  }
}

void showToast(BuildContext context, String message) {
  ScaffoldMessenger.of(context)
    ..hideCurrentSnackBar()
    ..showSnackBar(SnackBar(content: Text(message), duration: const Duration(milliseconds: 1600)));
}
