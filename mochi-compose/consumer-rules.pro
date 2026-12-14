# 上游 mochi-compose 0.3.0 自带的消费端规则。
# 按压反馈要知道自己是否在滚动容器里（在里面时延迟按下、滚动接手时收回），
# 按名字读取 foundation 滚动容器节点的 TraverseKey，混淆时保留它。
-keepnames class androidx.compose.foundation.gestures.ScrollableContainerNode
-keepclassmembers class androidx.compose.foundation.gestures.ScrollableContainerNode {
    public static ** TraverseKey;
}
