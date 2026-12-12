// GamePreviewDialog 组件测试：验证 Web 侧游戏预览的核心契约——
// 有 url 时内嵌 iframe 预览、新窗口兜底打开、无 url 时空态、外链型内嵌告警。
// 纯组件级测试（stub Element Plus 组件），不依赖后端与真实 MinIO。
import { describe, it, expect, beforeEach, vi } from 'vitest';
import { mount } from '@vue/test-utils';
import GamePreviewDialog from '@/views/platform/game/components/GamePreviewDialog.vue';

const globalStubs = {
  'el-dialog': {
    props: ['modelValue', 'title', 'width'],
    template: `
      <div v-if="modelValue" class="dialog">
        <div class="dialog-header"><slot name="header" /></div>
        <div class="dialog-body"><slot /></div>
        <div class="dialog-footer"><slot name="footer" /></div>
      </div>
    `,
  },
  'el-button': {
    props: ['type', 'disabled'],
    template:
      '<button :disabled="disabled" :data-type="type" @click="$emit(\'click\')"><slot /></button>',
  },
  'el-tag': {
    props: ['type', 'size', 'effect'],
    template: '<span class="tag" :data-type="type"><slot /></span>',
  },
  'el-alert': {
    props: ['type', 'title', 'closable', 'showIcon'],
    template: '<div class="alert" :data-type="type">{{ title }}</div>',
  },
  'el-icon': {
    template: '<span class="icon"><slot /></span>',
  },
};

const makeGame = (overrides = {}) => ({
  id: 1,
  title: '测试游戏',
  gameKey: 'test-game',
  url: 'https://minio.example/game/test-game/index.html',
  sourceType: 1,
  ...overrides,
});

const mountDialog = (game) =>
  mount(GamePreviewDialog, {
    props: { modelValue: true, game },
    global: { stubs: globalStubs },
  });

const findNewWindowButton = (wrapper) =>
  wrapper.findAll('button').find((b) => b.text().includes('在新窗口打开'));

describe('GamePreviewDialog', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('有可玩地址时内嵌 iframe 预览，src / title 正确', () => {
    const game = makeGame();
    const wrapper = mountDialog(game);

    const iframe = wrapper.find('iframe.preview-iframe');
    expect(iframe.exists()).toBe(true);
    expect(iframe.attributes('src')).toBe(game.url);
    expect(iframe.attributes('title')).toContain(game.title);
    expect(wrapper.find('.preview-empty').exists()).toBe(false);

    wrapper.unmount();
  });

  it('点击「在新窗口打开」以 noopener 方式打开可玩地址', async () => {
    const openSpy = vi.spyOn(window, 'open').mockImplementation(() => null);
    const game = makeGame();
    const wrapper = mountDialog(game);

    const btn = findNewWindowButton(wrapper);
    expect(btn).toBeTruthy();
    await btn.trigger('click');

    expect(openSpy).toHaveBeenCalledWith(game.url, '_blank', 'noopener,noreferrer');
    wrapper.unmount();
  });

  it('无可玩地址时展示空态、不渲染 iframe，且新窗口按钮禁用', () => {
    const wrapper = mountDialog(makeGame({ url: '' }));

    expect(wrapper.find('iframe.preview-iframe').exists()).toBe(false);
    expect(wrapper.find('.preview-empty').exists()).toBe(true);
    expect(findNewWindowButton(wrapper).attributes('disabled')).toBeDefined();

    wrapper.unmount();
  });

  it('外链型游戏提示可能无法内嵌，上传型不提示', () => {
    const external = mountDialog(makeGame({ sourceType: 2 }));
    expect(external.find('.alert').exists()).toBe(true);
    expect(external.find('.alert').attributes('data-type')).toBe('warning');
    external.unmount();

    const internal = mountDialog(makeGame({ sourceType: 1 }));
    expect(internal.find('.alert').exists()).toBe(false);
    internal.unmount();
  });
});
