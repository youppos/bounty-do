import 'dart:convert';
import 'dart:typed_data';
import 'package:flutter/services.dart';
import 'package:flutter/widgets.dart';
import 'package:flutter_local_notifications/flutter_local_notifications.dart';
import 'package:timezone/data/latest_all.dart' as tz;
import 'package:timezone/timezone.dart' as tz;
import 'package:flutter_timezone/flutter_timezone.dart';
import 'package:get/get.dart';
import 'package:shared_preferences/shared_preferences.dart';
import '../models/task_model.dart';
import '../models/check_in_model.dart';
import '../controllers/task_controller.dart';
import '../ui/widgets/alarm_trigger_dialog.dart';
import 'package:permission_handler/permission_handler.dart';

@pragma('vm:entry-point')
void notificationTapBackground(NotificationResponse notificationResponse) async {
  WidgetsFlutterBinding.ensureInitialized();
  final payload = notificationResponse.payload;
  if (payload == null || payload.isEmpty) return;

  try {
    final Map<String, dynamic> data = jsonDecode(payload);
    final String type = data['type'] ?? '';
    final String id = data['id'] ?? '';
    final String? actionId = notificationResponse.actionId;

    if (actionId == 'complete' || actionId == 'snooze') {
      final prefs = await SharedPreferences.getInstance();

      if (type == 'alarm' || type == 'reminder') {
        final String? tasksJson = prefs.getString('saved_tasks');
        if (tasksJson != null) {
          final List<dynamic> decoded = jsonDecode(tasksJson);
          final tasks = decoded.map((item) => TaskModel.fromMap(item as Map<String, dynamic>)).toList();
          final index = tasks.indexWhere((t) => t.id == id);
          if (index != -1) {
            if (actionId == 'complete') {
              tasks[index].isCompleted = true;
              tasks[index].completedAt = DateTime.now();
            } else if (actionId == 'snooze') {
              if (tasks[index].deadline != null) {
                tasks[index].deadline = tasks[index].deadline!.add(const Duration(minutes: 10));
              }
            }
            final listMap = tasks.map((t) => t.toMap()).toList();
            await prefs.setString('saved_tasks', jsonEncode(listMap));
          }
        }
      } else if (type == 'checkin') {
        if (actionId == 'complete') {
          final String? checkInsJson = prefs.getString('saved_check_ins');
          if (checkInsJson != null) {
            final List<dynamic> decoded = jsonDecode(checkInsJson);
            final checkIns = decoded.map((item) => CheckInModel.fromMap(item as Map<String, dynamic>)).toList();
            final index = checkIns.indexWhere((c) => c.id == id);
            if (index != -1) {
              final todayStr = DateTime.now().toString().split(' ')[0];
              if (!checkIns[index].history.contains(todayStr)) {
                checkIns[index].history.add(todayStr);
              }
              final listMap = checkIns.map((c) => c.toMap()).toList();
              await prefs.setString('saved_check_ins', jsonEncode(listMap));
            }
          }
        }
      }
    }
  } catch (e) {
    // Ignore errors in background isolate
  }
}

void handleNotificationAction(NotificationResponse response) {
  final payload = response.payload;
  if (payload == null || payload.isEmpty) return;

  try {
    final Map<String, dynamic> data = jsonDecode(payload);
    final String type = data['type'] ?? '';
    final String id = data['id'] ?? '';
    final String? actionId = response.actionId;

    if (!Get.isRegistered<TaskController>()) return;
    final taskController = Get.find<TaskController>();

    if (type == 'alarm' || type == 'reminder') {
      if (actionId == 'snooze') {
        taskController.snoozeAlarm(id);
      } else if (actionId == 'complete') {
        taskController.completeAlarmTask(id);
      } else {
        final task = taskController.tasks.firstWhereOrNull((t) => t.id == id);
        if (task != null && !task.isCompleted) {
          if (type == 'alarm') {
            taskController.activeAlarmTask.value = task;
            Get.dialog(
              AlarmTriggerDialog(task: task),
              barrierDismissible: false,
            );
          }
        }
      }
    } else if (type == 'checkin') {
      if (actionId == 'complete') {
        final todayStr = DateTime.now().toString().split(' ')[0];
        taskController.toggleCheckInStatus(id, todayStr);
      }
    }
  } catch (e) {
    // ignore
  }
}

class AndroidPermissionStatuses {
  final bool notifications;
  final bool exactAlarm;
  final bool fullScreenIntent;
  final bool batteryOptimization;
  final bool overlay;
  final bool guardianEnabled;
  final bool guardianRunning;
  final int pendingCount;
  final bool systemClockSyncEnabled;
  final String guardianError;
  final String brand;

  const AndroidPermissionStatuses({
    required this.notifications,
    required this.exactAlarm,
    required this.fullScreenIntent,
    required this.batteryOptimization,
    required this.overlay,
    required this.guardianEnabled,
    required this.guardianRunning,
    required this.pendingCount,
    this.systemClockSyncEnabled = true,
    this.guardianError = '',
    this.brand = '',
  });

  factory AndroidPermissionStatuses.fromMap(Map<dynamic, dynamic>? map) {
    if (map == null) {
      return const AndroidPermissionStatuses(
        notifications: true,
        exactAlarm: true,
        fullScreenIntent: true,
        batteryOptimization: true,
        overlay: true,
        guardianEnabled: true,
        guardianRunning: false,
        pendingCount: 0,
        systemClockSyncEnabled: true,
        guardianError: '',
        brand: '',
      );
    }
    return AndroidPermissionStatuses(
      notifications: map['notifications'] == true,
      exactAlarm: map['exactAlarm'] == true,
      fullScreenIntent: map['fullScreenIntent'] == true,
      batteryOptimization: map['batteryOptimization'] == true,
      overlay: map['overlay'] == true,
      guardianEnabled: map['guardianEnabled'] != false,
      guardianRunning: map['guardianRunning'] == true,
      pendingCount: (map['pendingCount'] as num?)?.toInt() ?? 0,
      systemClockSyncEnabled: map['systemClockSyncEnabled'] != false,
      guardianError: (map['guardianError'] as String?) ?? '',
      brand: (map['brand'] as String?) ?? '',
    );
  }

  bool get allGranted =>
      notifications && exactAlarm && fullScreenIntent && batteryOptimization && overlay;
}

class NotificationService {
  static final NotificationService _instance = NotificationService._internal();
  factory NotificationService() => _instance;
  NotificationService._internal();

  static const MethodChannel _nativeChannel =
      MethodChannel('com.example.gamified_todo/native_alarm');

  final FlutterLocalNotificationsPlugin _plugin = FlutterLocalNotificationsPlugin();
  bool _isInitialized = false;
  VoidCallback? _onPendingActionsCallback;

  static const String channelRemindersId = 'bounty_reminders_channel';
  static const String channelAlarmsId = 'bounty_alarms_channel';

  void setPendingActionsListener(VoidCallback? callback) {
    _onPendingActionsCallback = callback;
  }

  Future<void> init() async {
    if (_isInitialized || TaskController.isTesting) return;

    if (GetPlatform.isAndroid) {
      _nativeChannel.setMethodCallHandler((call) async {
        if (call.method == 'onPendingActionsAvailable') {
          _onPendingActionsCallback?.call();
        }
      });
    }

    tz.initializeTimeZones();
    try {
      final timeZoneInfo = await FlutterTimezone.getLocalTimezone();
      tz.setLocalLocation(tz.getLocation(timeZoneInfo.identifier));
    } catch (e) {
      // Fallback
    }

    const androidSettings = AndroidInitializationSettings('@mipmap/ic_launcher');
    const darwinSettings = DarwinInitializationSettings(
      requestAlertPermission: true,
      requestBadgePermission: true,
      requestSoundPermission: true,
    );
    const initSettings = InitializationSettings(
      android: androidSettings,
      iOS: darwinSettings,
      macOS: darwinSettings,
    );

    await _plugin.initialize(
      settings: initSettings,
      onDidReceiveNotificationResponse: (response) {
        handleNotificationAction(response);
      },
      onDidReceiveBackgroundNotificationResponse: notificationTapBackground,
    );

    final android = _plugin.resolvePlatformSpecificImplementation<
        AndroidFlutterLocalNotificationsPlugin>();
    if (android != null) {
      const reminderChannel = AndroidNotificationChannel(
        channelRemindersId,
        '待办与打卡提醒',
        description: '任务到期与每日习惯打卡通知',
        importance: Importance.high,
        playSound: true,
        enableVibration: true,
      );

      final alarmChannel = AndroidNotificationChannel(
        channelAlarmsId,
        '任务截止强闹钟',
        description: '任务截止时间高优先级强提醒闹钟',
        importance: Importance.max,
        playSound: true,
        sound: const RawResourceAndroidNotificationSound('jackpot'),
        enableVibration: true,
        vibrationPattern: Int64List.fromList([0, 1000, 500, 1000, 500, 1000, 500, 1000]),
        audioAttributesUsage: AudioAttributesUsage.alarm,
      );

      await android.createNotificationChannel(reminderChannel);
      await android.createNotificationChannel(alarmChannel);

      // Clear any legacy plugin-scheduled alarms so native engine is single source of truth on Android
      try {
        await _plugin.cancelAll();
      } catch (_) {}
    }

    _isInitialized = true;
  }

  Future<bool> requestPermissions() async {
    if (TaskController.isTesting) return true;
    if (GetPlatform.isAndroid) {
      final android = _plugin.resolvePlatformSpecificImplementation<
          AndroidFlutterLocalNotificationsPlugin>();
      bool notifGranted = true;
      if (android != null) {
        try {
          notifGranted = await android.requestNotificationsPermission() ?? false;
        } catch (_) {}
      }

      try {
        final status = await getAndroidPermissionStatuses();
        if (!status.batteryOptimization && await Permission.ignoreBatteryOptimizations.isDenied) {
          await Permission.ignoreBatteryOptimizations.request();
        }
        if (!status.exactAlarm && android != null) {
          await android.requestExactAlarmsPermission();
        }
        if (!status.fullScreenIntent && android != null) {
          await android.requestFullScreenIntentPermission();
        }
        if (!status.overlay && await Permission.systemAlertWindow.isDenied) {
          await Permission.systemAlertWindow.request();
        }
      } catch (_) {}

      return notifGranted;
    }
    return true;
  }

  Future<bool> areNotificationsEnabled() async {
    if (TaskController.isTesting) return true;
    if (GetPlatform.isAndroid) {
      final status = await getAndroidPermissionStatuses();
      return status.notifications;
    }
    return true;
  }

  Future<AndroidPermissionStatuses> getAndroidPermissionStatuses() async {
    if (!GetPlatform.isAndroid || TaskController.isTesting) {
      return AndroidPermissionStatuses.fromMap(null);
    }
    try {
      final map = await _nativeChannel.invokeMapMethod<dynamic, dynamic>('getPermissionStatuses');
      return AndroidPermissionStatuses.fromMap(map);
    } catch (_) {
      return AndroidPermissionStatuses.fromMap(null);
    }
  }

  Future<void> openAndroidSetting(String methodName) async {
    if (!GetPlatform.isAndroid || TaskController.isTesting) return;
    try {
      await _nativeChannel.invokeMethod(methodName);
    } catch (_) {}
  }

  Future<void> setGuardianEnabled(bool enabled) async {
    if (!GetPlatform.isAndroid || TaskController.isTesting) return;
    try {
      await _nativeChannel.invokeMethod('setGuardianEnabled', {'enabled': enabled});
    } catch (_) {}
  }

  Future<void> setSystemClockSyncEnabled(bool enabled) async {
    if (!GetPlatform.isAndroid || TaskController.isTesting) return;
    try {
      await _nativeChannel.invokeMethod('setSystemClockSyncEnabled', {'enabled': enabled});
    } catch (_) {}
  }

  Future<String?> persistCustomRingtone({
    String? sourcePath,
    required String fileName,
    String? base64Data,
  }) async {
    if (!GetPlatform.isAndroid || TaskController.isTesting) return sourcePath;
    try {
      return await _nativeChannel.invokeMethod<String>('persistCustomRingtone', {
        'sourcePath': sourcePath,
        'fileName': fileName,
        'base64Data': base64Data,
      });
    } catch (_) {
      return sourcePath;
    }
  }

  Future<bool> testSystemClockNextMinute() async {
    if (!GetPlatform.isAndroid || TaskController.isTesting) return false;
    try {
      String ringtoneType = 'preset';
      String? ringtonePath = 'audio/jackpot.wav';
      String ringtoneName = '宝藏金币 (默认)';

      if (Get.isRegistered<TaskController>()) {
        final taskController = Get.find<TaskController>();
        for (final t in taskController.tasks.reversed) {
          if (!t.isCompleted && t.hasAlarm) {
            ringtoneType = t.ringtoneType;
            ringtonePath = t.ringtonePath;
            ringtoneName = t.ringtoneName;
            break;
          }
        }
      }

      final ok = await _nativeChannel.invokeMethod<bool>('testSystemClockNextMinute', {
        'ringtoneType': ringtoneType,
        'ringtonePath': ringtonePath,
        'ringtoneName': ringtoneName,
      });
      return ok ?? false;
    } catch (_) {
      return false;
    }
  }

  Future<void> stopActiveAlarm() async {
    if (!GetPlatform.isAndroid || TaskController.isTesting) return;
    try {
      await _nativeChannel.invokeMethod('stopActiveAlarm');
    } catch (_) {}
  }

  Future<bool> testAlarmInSeconds({int seconds = 5}) async {
    if (!GetPlatform.isAndroid || TaskController.isTesting) return false;
    try {
      final ok = await _nativeChannel.invokeMethod<bool>('testAlarmInSeconds', {'seconds': seconds});
      return ok ?? false;
    } catch (_) {
      return false;
    }
  }

  Future<void> testOverlayNow() async {
    if (!GetPlatform.isAndroid || TaskController.isTesting) return;
    try {
      await _nativeChannel.invokeMethod('testOverlayNow');
    } catch (_) {}
  }

  Future<List<Map<String, dynamic>>> consumePendingActions() async {
    if (!GetPlatform.isAndroid || TaskController.isTesting) return [];
    try {
      final raw = await _nativeChannel.invokeMethod<String>('consumePendingActions');
      if (raw == null || raw.isEmpty || raw == '[]') return [];
      final List<dynamic> decoded = jsonDecode(raw);
      return decoded.whereType<Map>().map((e) => Map<String, dynamic>.from(e)).toList();
    } catch (_) {
      return [];
    }
  }

  int _getNotificationId(String id, {int offset = 0}) {
    return (id.hashCode + offset) & 0x7FFFFFFF;
  }

  Future<void> scheduleTaskAlarmOrReminder(
    TaskModel task, {
    bool syncSystemClock = false,
  }) async {
    if (TaskController.isTesting) return;
    if (!_isInitialized) await init();

    if (GetPlatform.isAndroid) {
      await _nativeChannel.invokeMethod('cancelAlarm', {'id': task.id, 'type': 'alarm'});
      await _nativeChannel.invokeMethod('cancelAlarm', {'id': task.id, 'type': 'reminder'});

      if (task.isCompleted || task.deadline == null) return;
      final now = DateTime.now();
      if (task.deadline!.isBefore(now)) return;

      if (task.hasAlarm || task.hasReminder) {
        final type = task.hasAlarm ? 'alarm' : 'reminder';
        final body = task.description?.isNotEmpty == true
            ? task.description!
            : (task.hasAlarm
                ? '截止时间已到，完成任务可获取 ${task.coinReward} 金币奖励！'
                : '已到达计划完成时间，及时完成保持自律！');
        try {
          await _nativeChannel.invokeMethod('scheduleAlarm', {
            'id': task.id,
            'type': type,
            'title': task.title,
            'body': body,
            'triggerAtMillis': task.deadline!.millisecondsSinceEpoch,
            'coinReward': task.coinReward,
            'ringtonePath': task.ringtonePath,
            'isDaily': false,
            'hour': task.deadline!.hour,
            'minute': task.deadline!.minute,
          });
          if (syncSystemClock && task.hasAlarm) {
            await _nativeChannel.invokeMethod('syncTaskToSystemClock', {
              'id': task.id,
              'triggerAtMillis': task.deadline!.millisecondsSinceEpoch,
              'title': task.title,
              'force': false,
              'ringtoneType': task.ringtoneType,
              'ringtonePath': task.ringtonePath,
              'ringtoneName': task.ringtoneName,
            });
          }
        } catch (e) {
          debugPrint("Native schedule task notification failed: $e");
        }
      }
      return;
    }

    final reminderId = _getNotificationId(task.id, offset: 0);
    final alarmId = _getNotificationId(task.id, offset: 1);

    await _plugin.cancel(id: reminderId);
    await _plugin.cancel(id: alarmId);

    if (task.isCompleted || task.deadline == null) return;

    final now = DateTime.now();
    if (task.deadline!.isBefore(now)) return;

    final scheduledDate = tz.TZDateTime.from(task.deadline!, tz.local);

    try {
      if (task.hasAlarm) {
        final payload = jsonEncode({
          'type': 'alarm',
          'id': task.id,
          'title': task.title,
        });

        final notifDetails = NotificationDetails(
          iOS: const DarwinNotificationDetails(
            sound: 'jackpot.wav',
            presentAlert: true,
            presentSound: true,
            interruptionLevel: InterruptionLevel.timeSensitive,
          ),
        );

        await _plugin.zonedSchedule(
          id: alarmId,
          title: '⏰ 任务截止闹钟：${task.title}',
          body: task.description?.isNotEmpty == true
              ? task.description!
              : '截止时间已到，完成任务可获取 ${task.coinReward} 金币奖励！',
          scheduledDate: scheduledDate,
          notificationDetails: notifDetails,
          androidScheduleMode: AndroidScheduleMode.alarmClock,
          payload: payload,
        );
      } else if (task.hasReminder) {
        final payload = jsonEncode({
          'type': 'reminder',
          'id': task.id,
          'title': task.title,
        });

        const notifDetails = NotificationDetails(
          iOS: DarwinNotificationDetails(presentAlert: true, presentSound: true),
        );

        await _plugin.zonedSchedule(
          id: reminderId,
          title: '📌 待办提醒：${task.title}',
          body: task.description?.isNotEmpty == true
              ? task.description!
              : '已到达计划完成时间，及时完成保持自律！',
          scheduledDate: scheduledDate,
          notificationDetails: notifDetails,
          androidScheduleMode: AndroidScheduleMode.alarmClock,
          payload: payload,
        );
      }
    } catch (e) {
      debugPrint("Schedule task notification failed: $e");
    }
  }

  Future<void> cancelTaskNotification(String taskId) async {
    if (TaskController.isTesting) return;
    if (!_isInitialized) await init();
    if (GetPlatform.isAndroid) {
      try {
        await _nativeChannel.invokeMethod('cancelAlarm', {'id': taskId, 'type': 'alarm'});
        await _nativeChannel.invokeMethod('cancelAlarm', {'id': taskId, 'type': 'reminder'});
      } catch (_) {}
      return;
    }
    await _plugin.cancel(id: _getNotificationId(taskId, offset: 0));
    await _plugin.cancel(id: _getNotificationId(taskId, offset: 1));
  }

  Future<void> scheduleCheckInReminder(CheckInModel checkIn) async {
    if (TaskController.isTesting) return;
    if (!_isInitialized) await init();

    if (GetPlatform.isAndroid) {
      await _nativeChannel.invokeMethod('cancelAlarm', {'id': checkIn.id, 'type': 'checkin'});
    } else {
      final checkInId = _getNotificationId(checkIn.id, offset: 2);
      await _plugin.cancel(id: checkInId);
    }

    if (checkIn.reminderTime == null || checkIn.reminderTime!.isEmpty) return;

    final parts = checkIn.reminderTime!.split(':');
    if (parts.length != 2) return;
    final hour = int.tryParse(parts[0]);
    final minute = int.tryParse(parts[1]);
    if (hour == null || minute == null) return;

    final now = DateTime.now();
    var scheduled = DateTime(now.year, now.month, now.day, hour, minute);
    if (scheduled.isBefore(now)) {
      scheduled = scheduled.add(const Duration(days: 1));
    }

    if (GetPlatform.isAndroid) {
      try {
        await _nativeChannel.invokeMethod('scheduleAlarm', {
          'id': checkIn.id,
          'type': 'checkin',
          'title': checkIn.title,
          'body': '到点打卡啦！坚持打卡可获得金币奖励哦！',
          'triggerAtMillis': scheduled.millisecondsSinceEpoch,
          'coinReward': checkIn.levelIndex == 0 ? 1 : 3,
          'ringtonePath': null,
          'isDaily': true,
          'hour': hour,
          'minute': minute,
        });
      } catch (e) {
        debugPrint("Native schedule checkin notification failed: $e");
      }
      return;
    }

    final checkInId = _getNotificationId(checkIn.id, offset: 2);
    final scheduledDate = tz.TZDateTime.from(scheduled, tz.local);

    final payload = jsonEncode({
      'type': 'checkin',
      'id': checkIn.id,
      'title': checkIn.title,
    });

    const notifDetails = NotificationDetails(
      iOS: DarwinNotificationDetails(presentAlert: true, presentSound: true),
    );

    try {
      await _plugin.zonedSchedule(
        id: checkInId,
        title: '🎯 习惯打卡提醒：${checkIn.title}',
        body: '到点打卡啦！坚持打卡可获得金币奖励哦！',
        scheduledDate: scheduledDate,
        notificationDetails: notifDetails,
        androidScheduleMode: AndroidScheduleMode.alarmClock,
        matchDateTimeComponents: DateTimeComponents.time,
        payload: payload,
      );
    } catch (e) {
      debugPrint("Schedule checkin notification failed: $e");
    }
  }

  Future<void> cancelCheckInNotification(String checkInId) async {
    if (TaskController.isTesting) return;
    if (!_isInitialized) await init();
    if (GetPlatform.isAndroid) {
      try {
        await _nativeChannel.invokeMethod('cancelAlarm', {'id': checkInId, 'type': 'checkin'});
      } catch (_) {}
      return;
    }
    await _plugin.cancel(id: _getNotificationId(checkInId, offset: 2));
  }

  Future<void> rescheduleAll({
    required List<TaskModel> tasks,
    required List<CheckInModel> checkIns,
  }) async {
    if (TaskController.isTesting) return;
    if (!_isInitialized) await init();

    for (var task in tasks) {
      if (!task.isCompleted && (task.hasAlarm || task.hasReminder) && task.deadline != null) {
        await scheduleTaskAlarmOrReminder(task);
      }
    }

    for (var checkIn in checkIns) {
      if (checkIn.reminderTime != null && checkIn.reminderTime!.isNotEmpty) {
        await scheduleCheckInReminder(checkIn);
      }
    }

    if (GetPlatform.isAndroid) {
      try {
        await _nativeChannel.invokeMethod('syncGuardian');
      } catch (_) {}
    }
  }
}
