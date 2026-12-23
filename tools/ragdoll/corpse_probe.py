"""在带采样时刻与不带采样时刻的姿态均成功解码后记录观测值。"""


def change(source, target, edits):
    text = source.read_text()
    for marker, replacement in edits:
        if text.count(marker) != 1:
            raise ValueError(f'{source} 的观测点不唯一：{marker}')
        text = text.replace(marker, replacement)
    target.write_text(text)
    return target


def decoded_edit(observation):
    marker = 'receivedAt = tickCount;'
    return marker, marker + '\n                ' + observation


def instrument_live(source, target):
    # 原始同步数据保留 sampleTick，重编码帧只含姿态。两列分别与对端的同一列比较。
    return change(source, target, [decoded_edit(r'''Live.poses.println(frame.source()+","+level().getGameTime()+","+frame.encode().hashCode());
                Live.frames.println(frame.source()+"\t"+level().getGameTime()+"\t"+tickCount+"\t"+frame.skeleton().id()+"\t"+pose+"\t"+frame.encode());''')])
