import 'package:flutter/cupertino.dart';
import 'package:flutter/material.dart';
import 'package:get/get.dart';
import '../../controllers/settings_controller.dart';
import '../../controllers/theme_controller.dart';
import '../../controllers/task_controller.dart';
import '../../services/notification_service.dart';
import '../theme/app_theme.dart';

class SettingsScreen extends StatelessWidget {
  const SettingsScreen({super.key});

  void _showGameplayGuide(BuildContext context) {
    showDialog(
      context: context,
      builder: (context) {
        final isDark = Theme.of(context).brightness == Brightness.dark;
        return Dialog(
          backgroundColor: Colors.transparent,
          insetPadding: const EdgeInsets.symmetric(horizontal: 20, vertical: 24),
          child: Container(
            constraints: const BoxConstraints(maxWidth: 500),
            decoration: BoxDecoration(
              color: isDark ? Colors.grey.shade900.withOpacity(0.95) : Colors.white.withOpacity(0.95),
              borderRadius: BorderRadius.circular(24),
              border: Border.all(color: isDark ? Colors.white10 : Colors.black12),
              boxShadow: [
                BoxShadow(
                  color: Colors.black.withOpacity(0.2),
                  blurRadius: 15,
                  offset: const Offset(0, 10),
                )
              ]
            ),
            padding: const EdgeInsets.all(24),
            child: SingleChildScrollView(
              child: Column(
                mainAxisSize: MainAxisSize.min,
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    children: [
                      Icon(Icons.sports_esports_rounded, color: Theme.of(context).primaryColor, size: 28),
                      const SizedBox(width: 12),
                      Expanded(
                        child: Text(
                          'gameplay_guide_title'.tr,
                          style: TextStyle(
                            fontSize: 18,
                            fontWeight: FontWeight.bold,
                            color: isDark ? Colors.white : Colors.black87,
                            fontFamily: 'Inter',
                          ),
                        ),
                      ),
                      IconButton(
                        icon: Icon(Icons.close, color: isDark ? Colors.white60 : Colors.black54, size: 20),
                        onPressed: () => Navigator.pop(context),
                      )
                    ],
                  ),
                  const Divider(height: 20, color: Colors.white24),
                  Text(
                    'gameplay_guide'.tr,
                    style: TextStyle(
                      fontSize: 14,
                      height: 1.6,
                      color: isDark ? Colors.white70 : Colors.black87,
                      fontFamily: 'Inter',
                    ),
                  ),
                  const SizedBox(height: 24),
                  SizedBox(
                    width: double.infinity,
                    child: ElevatedButton(
                      onPressed: () => Navigator.pop(context),
                      style: ElevatedButton.styleFrom(
                        backgroundColor: Theme.of(context).primaryColor,
                        foregroundColor: Colors.white,
                        shape: RoundedRectangleBorder(
                          borderRadius: BorderRadius.circular(12),
                        ),
                        padding: const EdgeInsets.symmetric(vertical: 14),
                      ),
                      child: const Text('OK', style: TextStyle(fontWeight: FontWeight.bold)),
                    ),
                  )
                ],
              ),
            ),
          ),
        );
      },
    );
  }

  void _showBatteryGuide(BuildContext context) {
    showDialog(
      context: context,
      builder: (context) {
        final isDark = Theme.of(context).brightness == Brightness.dark;
        return Dialog(
          backgroundColor: Colors.transparent,
          insetPadding: const EdgeInsets.symmetric(horizontal: 20, vertical: 24),
          child: Container(
            constraints: const BoxConstraints(maxWidth: 500),
            decoration: BoxDecoration(
              color: isDark ? Colors.grey.shade900.withOpacity(0.95) : Colors.white.withOpacity(0.95),
              borderRadius: BorderRadius.circular(24),
              border: Border.all(color: isDark ? Colors.white10 : Colors.black12),
              boxShadow: [
                BoxShadow(
                  color: Colors.black.withOpacity(0.2),
                  blurRadius: 15,
                  offset: const Offset(0, 10),
                )
              ]
            ),
            padding: const EdgeInsets.all(24),
            child: SingleChildScrollView(
              child: Column(
                mainAxisSize: MainAxisSize.min,
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    children: [
                      Icon(Icons.battery_charging_full_rounded, color: Colors.orange.shade700, size: 28),
                      const SizedBox(width: 12),
                      Expanded(
                        child: Text(
                          'battery_guide_title'.tr,
                          style: TextStyle(
                            fontSize: 17,
                            fontWeight: FontWeight.bold,
                            color: isDark ? Colors.white : Colors.black87,
                            fontFamily: 'Inter',
                          ),
                        ),
                      ),
                      IconButton(
                        icon: Icon(Icons.close, color: isDark ? Colors.white60 : Colors.black54, size: 20),
                        onPressed: () => Navigator.pop(context),
                      )
                    ],
                  ),
                  const Divider(height: 20, color: Colors.white24),
                  Text(
                    'battery_guide_content'.tr,
                    style: TextStyle(
                      fontSize: 14,
                      height: 1.6,
                      color: isDark ? Colors.white70 : Colors.black87,
                      fontFamily: 'Inter',
                    ),
                  ),
                  const SizedBox(height: 24),
                  SizedBox(
                    width: double.infinity,
                    child: ElevatedButton(
                      onPressed: () => Navigator.pop(context),
                      style: ElevatedButton.styleFrom(
                        backgroundColor: Theme.of(context).primaryColor,
                        foregroundColor: Colors.white,
                        shape: RoundedRectangleBorder(
                          borderRadius: BorderRadius.circular(12),
                        ),
                        padding: const EdgeInsets.symmetric(vertical: 14),
                      ),
                      child: const Text('OK', style: TextStyle(fontWeight: FontWeight.bold)),
                    ),
                  )
                ],
              ),
            ),
          ),
        );
      },
    );
  }

  @override
  Widget build(BuildContext context) {
    final settingsController = Get.find<SettingsController>();
    final themeController = Get.find<ThemeController>();
    final isDark = Theme.of(context).brightness == Brightness.dark;

    return Scaffold(
      backgroundColor: Theme.of(context).scaffoldBackgroundColor,
      appBar: AppBar(
        backgroundColor: Colors.transparent,
        elevation: 0,
        iconTheme: IconThemeData(color: isDark ? Colors.white : Colors.black87),
        title: Text('settings'.tr, style: TextStyle(color: isDark ? Colors.white : Colors.black87, fontWeight: FontWeight.bold, fontFamily: 'Inter')),
        centerTitle: true,
      ),
      body: ListView(
        padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 20),
        children: [
          _buildSectionTitle('gameplay_guide_title'.tr, context),
          _buildGroupContainer(
            context: context,
            child: Material(
              color: Colors.transparent,
              child: InkWell(
                onTap: () => _showGameplayGuide(context),
                child: Container(
                  padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 16),
                  child: Row(
                    children: [
                      Icon(Icons.help_center_rounded, color: Theme.of(context).primaryColor, size: 24),
                      const SizedBox(width: 12),
                      Expanded(
                        child: Text(
                          'gameplay_guide_title'.tr,
                          style: TextStyle(
                            fontSize: 16,
                            fontWeight: FontWeight.w600,
                            color: Theme.of(context).textTheme.bodyLarge?.color,
                            fontFamily: 'Inter',
                          ),
                        ),
                      ),
                      const Icon(Icons.arrow_forward_ios_rounded, color: Colors.grey, size: 16),
                    ],
                  ),
                ),
              ),
            ),
          ),
          
          const SizedBox(height: 24),
          _buildSectionTitle('preset_title'.tr, context),
          _buildGroupContainer(
            context: context,
            child: Obx(() {
              List<Widget> children = [];
              final presetNames = [
                '一般/重要/紧急/重要且紧急/极其重要紧急', // Eisenhower
                '普通/优秀/稀有/史诗/传说', // RPG
                '微耗能/轻度专注/深度专注/核心挑战/极限突破', // Focus
                '日常琐事/自我提升/工作学习/关键里程碑/终极挑战', // Life Pillars
                '★☆☆☆☆/★★☆☆☆/★★★☆☆/★★★★☆/★★★★★', // Stars
                'preset_custom'.tr // Custom
              ];
              
              for (int i = 0; i < presetNames.length; i++) {
                children.add(_buildRadioRow(
                  context: context,
                  title: presetNames[i],
                  isSelected: settingsController.selectedPresetIndex.value == i,
                  onTap: () => settingsController.changePresetIndex(i),
                  isLast: i == presetNames.length - 1 && settingsController.selectedPresetIndex.value != 5,
                ));
              }
              
              if (settingsController.selectedPresetIndex.value == 5) {
                children.add(
                  Container(
                    padding: const EdgeInsets.all(16),
                    color: isDark ? Colors.white.withOpacity(0.02) : Colors.black.withOpacity(0.01),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          'preset_custom'.tr,
                          style: TextStyle(
                            fontSize: 14,
                            fontWeight: FontWeight.bold,
                            color: Theme.of(context).primaryColor,
                            fontFamily: 'Inter',
                          ),
                        ),
                        const SizedBox(height: 12),
                        ...List.generate(5, (levelIdx) {
                          return Padding(
                            padding: const EdgeInsets.only(bottom: 8),
                            child: Row(
                              children: [
                                Text('${levelIdx + 1}: ', style: const TextStyle(fontWeight: FontWeight.bold, color: Colors.grey, fontFamily: 'Inter')),
                                const SizedBox(width: 8),
                                Expanded(
                                  child: TextField(
                                    controller: settingsController.customNameControllers[levelIdx],
                                    style: const TextStyle(fontSize: 15, fontFamily: 'Inter'),
                                    decoration: InputDecoration(
                                      isDense: true,
                                      contentPadding: const EdgeInsets.symmetric(horizontal: 10, vertical: 8),
                                      border: OutlineInputBorder(
                                        borderRadius: BorderRadius.circular(8),
                                      ),
                                    ),
                                  ),
                                ),
                              ],
                            ),
                          );
                        }),
                      ],
                    ),
                  )
                );
              }
              
              return Column(children: children);
            }),
          ),

          const SizedBox(height: 24),
          _buildSectionTitle('change_theme'.tr, context),
          _buildGroupContainer(
            context: context,
            child: Obx(() => Column(
              children: List.generate(10, (index) {
                return _buildRadioRow(
                  context: context,
                  title: 'theme_$index'.tr,
                  isSelected: themeController.currentThemeIndex.value == index,
                  onTap: () => themeController.changeTheme(index),
                  isLast: index == 9,
                  leading: Container(
                    width: 20, height: 20,
                    decoration: BoxDecoration(
                      shape: BoxShape.circle,
                      color: AppTheme.themes[index].primaryColor,
                      border: Border.all(color: Colors.grey.shade300)
                    ),
                  )
                );
              }),
            )),
          ),
          
          const SizedBox(height: 24),
          _buildSectionTitle('thickness_title'.tr, context),
          _buildGroupContainer(
            context: context,
            child: Obx(() => Column(
              children: List.generate(3, (index) {
                return _buildRadioRow(
                  context: context,
                  title: 'thickness_$index'.tr,
                  isSelected: settingsController.taskBorderThickness.value == index,
                  onTap: () => settingsController.changeTaskBorderThickness(index),
                  isLast: index == 2,
                );
              }),
            )),
          ),
          
          const SizedBox(height: 24),
          _buildSectionTitle('effect_title'.tr, context),
          _buildGroupContainer(
            context: context,
            child: Obx(() => Column(
              children: List.generate(5, (index) {
                return _buildRadioRow(
                  context: context,
                  title: 'effect_$index'.tr,
                  isSelected: settingsController.taskLightEffect.value == index,
                  onTap: () => settingsController.changeTaskLightEffect(index),
                  isLast: index == 4,
                );
              }),
            )),
          ),

          const SizedBox(height: 24),
          _buildSectionTitle('time_setting'.tr, context),
          _buildGroupContainer(
            context: context,
            child: Obx(() {
              final taskController = Get.find<TaskController>();
              return Column(
                children: [
                  _buildRadioRow(
                    context: context,
                    title: 'time_countdown'.tr,
                    isSelected: taskController.showAsCountdown.value,
                    onTap: () {
                      if (!taskController.showAsCountdown.value) taskController.toggleTimeDisplayMode();
                    },
                    isLast: false,
                  ),
                  _buildRadioRow(
                    context: context,
                    title: 'time_deadline'.tr,
                    isSelected: !taskController.showAsCountdown.value,
                    onTap: () {
                      if (taskController.showAsCountdown.value) taskController.toggleTimeDisplayMode();
                    },
                    isLast: true,
                  ),
                ],
              );
            }),
          ),
          
          const SizedBox(height: 24),
          _buildSectionTitle('language'.tr, context),
          _buildGroupContainer(
            context: context,
            child: Obx(() => Column(
              children: [
                _buildRadioRow(
                  context: context,
                  title: 'system_default'.tr,
                  isSelected: settingsController.selectedLanguage.value == 'system',
                  onTap: () => settingsController.changeLanguage('system'),
                  isLast: false,
                ),
                _buildRadioRow(
                  context: context,
                  title: 'english'.tr,
                  isSelected: settingsController.selectedLanguage.value == 'en_US',
                  onTap: () => settingsController.changeLanguage('en_US'),
                  isLast: false,
                ),
                _buildRadioRow(
                  context: context,
                  title: 'chinese'.tr,
                  isSelected: settingsController.selectedLanguage.value == 'zh_CN',
                  onTap: () => settingsController.changeLanguage('zh_CN'),
                  isLast: true,
                ),
              ],
            )),
          ),
          
          const SizedBox(height: 24),
          _buildSectionTitle('notification_permission_title'.tr, context),
          if (GetPlatform.isAndroid)
            _AndroidAlarmDiagnosticsSection(
              onShowBatteryGuide: () => _showBatteryGuide(context),
            )
          else
            _buildGroupContainer(
              context: context,
              child: Column(
                children: [
                  _buildClickableRow(
                    context: context,
                    title: 'notification_permission_desc'.tr,
                    leading: Icon(Icons.notifications_active_outlined, color: Theme.of(context).primaryColor, size: 22),
                    onTap: () async {
                      final granted = await NotificationService().requestPermissions();
                      Get.snackbar(
                        'notification_permission_title'.tr,
                        granted ? 'notification_granted'.tr : 'notification_denied'.tr,
                        snackPosition: SnackPosition.BOTTOM,
                        margin: const EdgeInsets.all(16),
                        duration: const Duration(seconds: 3),
                      );
                    },
                    isLast: false,
                  ),
                  _buildClickableRow(
                    context: context,
                    title: 'battery_guide_title'.tr,
                    leading: Icon(Icons.battery_charging_full_rounded, color: Colors.orange.shade700, size: 22),
                    onTap: () => _showBatteryGuide(context),
                    isLast: true,
                  ),
                ],
              ),
            ),
          const SizedBox(height: 40),
        ],
      ),
    );
  }

  Widget _buildSectionTitle(String title, BuildContext context) {
    return Padding(
      padding: const EdgeInsets.only(left: 16, bottom: 8),
      child: Text(
        title.toUpperCase(),
        style: TextStyle(
          fontSize: 13,
          fontWeight: FontWeight.w600,
          color: Theme.of(context).textTheme.bodySmall?.color?.withOpacity(0.6) ?? Colors.grey.shade600,
          fontFamily: 'Inter',
        ),
      ),
    );
  }

  Widget _buildGroupContainer({required BuildContext context, required Widget child}) {
    return Container(
      decoration: BoxDecoration(
        color: Theme.of(context).cardColor,
        borderRadius: BorderRadius.circular(16),
        boxShadow: [
          BoxShadow(
            color: Colors.black.withOpacity(0.03),
            blurRadius: 10,
            offset: const Offset(0, 4),
          )
        ]
      ),
      child: ClipRRect(
        borderRadius: BorderRadius.circular(16),
        child: child,
      ),
    );
  }

  Widget _buildRadioRow({
    required BuildContext context,
    required String title,
    required bool isSelected,
    required VoidCallback onTap,
    required bool isLast,
    Widget? leading,
  }) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final dividerColor = isDark ? Colors.white12 : Colors.black.withOpacity(0.05);
    
    return Material(
      color: Colors.transparent,
      child: InkWell(
        onTap: onTap,
        child: Container(
          padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 14),
          decoration: BoxDecoration(
            border: isLast ? null : Border(bottom: BorderSide(color: dividerColor, width: 1)),
          ),
          child: Row(
            children: [
              if (leading != null) ...[
                leading,
                const SizedBox(width: 12),
              ],
              Expanded(
                child: Text(
                  title,
                  style: TextStyle(
                    fontSize: 16,
                    fontWeight: isSelected ? FontWeight.w600 : FontWeight.w400,
                    color: Theme.of(context).textTheme.bodyLarge?.color,
                    fontFamily: 'Inter',
                  ),
                ),
              ),
              if (isSelected)
                Icon(CupertinoIcons.checkmark_alt, color: Theme.of(context).primaryColor, size: 22)
            ],
          ),
        ),
      ),
    );
  }

  Widget _buildClickableRow({
    required BuildContext context,
    required String title,
    required VoidCallback onTap,
    required bool isLast,
    Widget? leading,
    Widget? trailing,
  }) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final dividerColor = isDark ? Colors.white12 : Colors.black.withOpacity(0.05);
    
    return Material(
      color: Colors.transparent,
      child: InkWell(
        onTap: onTap,
        child: Container(
          padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 14),
          decoration: BoxDecoration(
            border: isLast ? null : Border(bottom: BorderSide(color: dividerColor, width: 1)),
          ),
          child: Row(
            children: [
              if (leading != null) ...[
                leading,
                const SizedBox(width: 12),
              ],
              Expanded(
                child: Text(
                  title,
                  style: TextStyle(
                    fontSize: 15,
                    fontWeight: FontWeight.w500,
                    color: Theme.of(context).textTheme.bodyLarge?.color,
                    fontFamily: 'Inter',
                  ),
                ),
              ),
              trailing ?? Icon(CupertinoIcons.chevron_right, color: isDark ? Colors.white38 : Colors.black26, size: 18),
            ],
          ),
        ),
      ),
    );
  }
}

class _AndroidAlarmDiagnosticsSection extends StatefulWidget {
  final VoidCallback onShowBatteryGuide;

  const _AndroidAlarmDiagnosticsSection({required this.onShowBatteryGuide});

  @override
  State<_AndroidAlarmDiagnosticsSection> createState() => _AndroidAlarmDiagnosticsSectionState();
}

class _AndroidAlarmDiagnosticsSectionState extends State<_AndroidAlarmDiagnosticsSection>
    with WidgetsBindingObserver {
  AndroidPermissionStatuses _status = AndroidPermissionStatuses.fromMap(null);

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    _refreshStatus();
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    super.dispose();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state == AppLifecycleState.resumed) {
      _refreshStatus();
    }
  }

  Future<void> _refreshStatus() async {
    final status = await NotificationService().getAndroidPermissionStatuses();
    if (mounted) {
      setState(() {
        _status = status;
      });
    }
  }

  Widget _buildPermissionRow({
    required BuildContext context,
    required String title,
    required bool granted,
    required IconData icon,
    required VoidCallback onTap,
    bool isLast = false,
  }) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final dividerColor = isDark ? Colors.white12 : Colors.black.withOpacity(0.05);

    return Material(
      color: Colors.transparent,
      child: InkWell(
        onTap: onTap,
        child: Container(
          padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 13),
          decoration: BoxDecoration(
            border: isLast ? null : Border(bottom: BorderSide(color: dividerColor, width: 1)),
          ),
          child: Row(
            children: [
              Icon(icon, color: granted ? Colors.green.shade600 : Colors.orange.shade600, size: 22),
              const SizedBox(width: 12),
              Expanded(
                child: Text(
                  title,
                  style: TextStyle(
                    fontSize: 15,
                    fontWeight: FontWeight.w500,
                    color: Theme.of(context).textTheme.bodyLarge?.color,
                    fontFamily: 'Inter',
                  ),
                ),
              ),
              Container(
                padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
                decoration: BoxDecoration(
                  color: (granted ? Colors.green : Colors.orange).withOpacity(0.14),
                  borderRadius: BorderRadius.circular(12),
                ),
                child: Text(
                  granted ? 'perm_status_ok'.tr : 'perm_status_missing'.tr,
                  style: TextStyle(
                    fontSize: 12,
                    fontWeight: FontWeight.w600,
                    color: granted ? Colors.green.shade700 : Colors.orange.shade800,
                    fontFamily: 'Inter',
                  ),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }

  Widget _buildActionRow({
    required BuildContext context,
    required String title,
    String? subtitle,
    required IconData icon,
    required Color iconColor,
    required VoidCallback onTap,
    Widget? trailing,
    bool isLast = false,
  }) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final dividerColor = isDark ? Colors.white12 : Colors.black.withOpacity(0.05);

    return Material(
      color: Colors.transparent,
      child: InkWell(
        onTap: onTap,
        child: Container(
          padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 13),
          decoration: BoxDecoration(
            border: isLast ? null : Border(bottom: BorderSide(color: dividerColor, width: 1)),
          ),
          child: Row(
            children: [
              Icon(icon, color: iconColor, size: 22),
              const SizedBox(width: 12),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      title,
                      style: TextStyle(
                        fontSize: 15,
                        fontWeight: FontWeight.w500,
                        color: Theme.of(context).textTheme.bodyLarge?.color,
                        fontFamily: 'Inter',
                      ),
                    ),
                    if (subtitle != null) ...[
                      const SizedBox(height: 2),
                      Text(
                        subtitle,
                        style: TextStyle(
                          fontSize: 12,
                          color: isDark ? Colors.white54 : Colors.black54,
                          fontFamily: 'Inter',
                        ),
                      ),
                    ],
                  ],
                ),
              ),
              trailing ?? Icon(CupertinoIcons.chevron_right, color: isDark ? Colors.white38 : Colors.black26, size: 18),
            ],
          ),
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final isDark = Theme.of(context).brightness == Brightness.dark;
    final guardianSubtitle = !_status.guardianEnabled
        ? 'guardian_off_desc'.tr
        : (_status.guardianRunning
            ? 'guardian_running_desc'.tr.replaceAll('@count', '${_status.pendingCount}')
            : 'guardian_ready_desc'.tr);

    return Container(
      decoration: BoxDecoration(
        color: Theme.of(context).cardColor,
        borderRadius: BorderRadius.circular(16),
        boxShadow: [
          BoxShadow(
            color: Colors.black.withOpacity(0.03),
            blurRadius: 10,
            offset: const Offset(0, 4),
          ),
        ],
      ),
      child: ClipRRect(
        borderRadius: BorderRadius.circular(16),
        child: Column(
          children: [
            Container(
              width: double.infinity,
              padding: const EdgeInsets.all(14),
              decoration: BoxDecoration(
                color: Colors.amber.withOpacity(isDark ? 0.14 : 0.10),
                border: Border(
                  bottom: BorderSide(
                    color: isDark ? Colors.white12 : Colors.black.withOpacity(0.05),
                    width: 1,
                  ),
                ),
              ),
              child: Row(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Icon(Icons.info_outline_rounded, color: Colors.amber.shade700, size: 20),
                  const SizedBox(width: 10),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          'coloros_swipe_warning_title'.tr,
                          style: TextStyle(
                            fontSize: 13,
                            fontWeight: FontWeight.bold,
                            color: isDark ? Colors.amber.shade200 : Colors.amber.shade900,
                            fontFamily: 'Inter',
                          ),
                        ),
                        const SizedBox(height: 4),
                        Text(
                          'coloros_swipe_warning_body'.tr,
                          style: TextStyle(
                            fontSize: 12,
                            height: 1.45,
                            color: isDark ? Colors.white70 : Colors.black87,
                            fontFamily: 'Inter',
                          ),
                        ),
                      ],
                    ),
                  ),
                ],
              ),
            ),
            _buildPermissionRow(
              context: context,
              title: 'perm_notif'.tr,
              granted: _status.notifications,
              icon: Icons.notifications_active_outlined,
              onTap: () => NotificationService().openAndroidSetting('openAppNotificationSettings'),
            ),
            _buildPermissionRow(
              context: context,
              title: 'perm_exact_alarm'.tr,
              granted: _status.exactAlarm,
              icon: Icons.alarm_on_outlined,
              onTap: () => NotificationService().openAndroidSetting('openExactAlarmSettings'),
            ),
            _buildPermissionRow(
              context: context,
              title: 'perm_fullscreen'.tr,
              granted: _status.fullScreenIntent,
              icon: Icons.fullscreen_rounded,
              onTap: () => NotificationService().openAndroidSetting('openFullScreenIntentSettings'),
            ),
            _buildPermissionRow(
              context: context,
              title: 'perm_battery'.tr,
              granted: _status.batteryOptimization,
              icon: Icons.battery_saver_rounded,
              onTap: () => NotificationService().openAndroidSetting('openBatterySettings'),
            ),
            _buildPermissionRow(
              context: context,
              title: 'perm_overlay'.tr,
              granted: _status.overlay,
              icon: Icons.layers_outlined,
              onTap: () => NotificationService().openAndroidSetting('openOverlaySettings'),
            ),
            _buildActionRow(
              context: context,
              title: 'guardian_title'.tr,
              subtitle: guardianSubtitle,
              icon: Icons.shield_outlined,
              iconColor: _status.guardianRunning ? Colors.green.shade600 : Theme.of(context).primaryColor,
              onTap: () async {
                final nextVal = !_status.guardianEnabled;
                await NotificationService().setGuardianEnabled(nextVal);
                await _refreshStatus();
              },
              trailing: Switch.adaptive(
                value: _status.guardianEnabled,
                onChanged: (val) async {
                  await NotificationService().setGuardianEnabled(val);
                  await _refreshStatus();
                },
              ),
            ),
            _buildActionRow(
              context: context,
              title: 'system_clock_sync_title'.tr,
              subtitle: 'system_clock_sync_desc'.tr,
              icon: Icons.access_alarm_rounded,
              iconColor: Colors.deepPurple.shade400,
              onTap: () async {
                final nextVal = !_status.systemClockSyncEnabled;
                await NotificationService().setSystemClockSyncEnabled(nextVal);
                await _refreshStatus();
              },
              trailing: Switch.adaptive(
                value: _status.systemClockSyncEnabled,
                onChanged: (val) async {
                  await NotificationService().setSystemClockSyncEnabled(val);
                  await _refreshStatus();
                },
              ),
            ),
            _buildActionRow(
              context: context,
              title: 'open_app_details_title'.tr,
              subtitle: 'open_app_details_desc'.tr,
              icon: Icons.tune_rounded,
              iconColor: Colors.indigo.shade400,
              onTap: () => NotificationService().openAndroidSetting('openAppDetails'),
            ),
            _buildActionRow(
              context: context,
              title: 'auto_start_permission'.tr,
              icon: Icons.rocket_launch_outlined,
              iconColor: Colors.blue.shade600,
              onTap: () => NotificationService().openAndroidSetting('openAutoStartOrAppDetails'),
            ),
            _buildActionRow(
              context: context,
              title: 'test_overlay_now'.tr,
              icon: Icons.picture_in_picture_alt_rounded,
              iconColor: Colors.teal.shade600,
              onTap: () async {
                if (!_status.overlay) {
                  await NotificationService().openAndroidSetting('openOverlaySettings');
                } else {
                  await NotificationService().testOverlayNow();
                }
              },
            ),
            _buildActionRow(
              context: context,
              title: 'test_alarm_5s'.tr,
              icon: Icons.play_circle_outline_rounded,
              iconColor: Colors.redAccent,
              onTap: () async {
                final ok = await NotificationService().testAlarmInSeconds(seconds: 5);
                await _refreshStatus();
                if (mounted) {
                  Get.snackbar(
                    'perm_diagnostics_title'.tr,
                    ok ? 'test_alarm_5s_started'.tr : 'notification_denied'.tr,
                    snackPosition: SnackPosition.BOTTOM,
                    backgroundColor: isDark ? Colors.grey.shade900 : Colors.white,
                    colorText: isDark ? Colors.white : Colors.black87,
                    margin: const EdgeInsets.all(16),
                    duration: const Duration(seconds: 4),
                  );
                }
              },
            ),
            _buildActionRow(
              context: context,
              title: 'test_system_clock_next_min'.tr,
              icon: Icons.alarm_add_rounded,
              iconColor: Colors.deepOrange,
              onTap: () async {
                final ok = await NotificationService().testSystemClockNextMinute();
                if (mounted) {
                  Get.snackbar(
                    'perm_diagnostics_title'.tr,
                    ok ? 'test_system_clock_started'.tr : 'test_system_clock_failed'.tr,
                    snackPosition: SnackPosition.BOTTOM,
                    backgroundColor: isDark ? Colors.grey.shade900 : Colors.white,
                    colorText: isDark ? Colors.white : Colors.black87,
                    margin: const EdgeInsets.all(16),
                    duration: const Duration(seconds: 5),
                  );
                }
              },
            ),
            _buildActionRow(
              context: context,
              title: 'battery_guide_title'.tr,
              icon: Icons.battery_charging_full_rounded,
              iconColor: Colors.orange.shade700,
              onTap: widget.onShowBatteryGuide,
              isLast: true,
            ),
          ],
        ),
      ),
    );
  }
}
