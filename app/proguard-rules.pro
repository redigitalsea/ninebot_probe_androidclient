# NinebotProbe R8 保留规则
#
# Room / Retrofit / OkHttp / kotlinx-serialization 库自带 consumer rules。
# 主要保留点：kotlinx-serialization 的 @Serializable 类由编译期生成的序列化器
#（serializer 引用为静态，无需额外 keep）；如 Release 包出现类缺失导致崩溃，
# 在此追加 -keep 规则后重新构建。

# androidsvg（SVG 解析）内部类引用均为静态调用，无需额外 keep。