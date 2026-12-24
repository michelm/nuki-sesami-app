# Preserve source file and line numbers for crash stack traces
-keepattributes SourceFile,LineNumberTable

# Keep generic signatures, annotations, and inner-class metadata required by Gson
-keepattributes Signature,*Annotation*,EnclosingMethod,InnerClasses

# Keep Gson JSON-RPC 2.0 data models and their serialized fields
-keep class com.example.nuki_sesami_app.jsonrpc.** { *; }

# Keep Eclipse Paho MQTTv5 ServiceLoader NetworkModuleFactory implementations & NLS bundles
-keep class org.eclipse.paho.mqttv5.client.spi.NetworkModuleFactory { *; }
-keep class * implements org.eclipse.paho.mqttv5.client.spi.NetworkModuleFactory { *; }
-keep class org.eclipse.paho.mqttv5.client.internal.nls.** { *; }
-dontwarn org.eclipse.paho.mqttv5.**
