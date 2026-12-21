import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import { ChipList, StatusMessage } from '@/shared/ui'

describe('StatusMessage', () => {
  it('announces errors as alerts', () => {
    const wrapper = mount(StatusMessage, {
      props: { variant: 'error' },
      slots: { default: 'Oops' },
    })
    expect(wrapper.get('[role=alert]').text()).toBe('Oops')
  })

  it('has a default loading text that screen readers hear', () => {
    const wrapper = mount(StatusMessage, { props: { variant: 'loading' } })
    expect(wrapper.get('[aria-live=polite]').text()).toBe('Loading…')
  })

  it('renders empty text without a live region', () => {
    const wrapper = mount(StatusMessage, {
      props: { variant: 'empty' },
      slots: { default: 'None' },
    })
    expect(wrapper.find('[role=alert]').exists()).toBe(false)
    expect(wrapper.find('[aria-live]').exists()).toBe(false)
  })
})

describe('ChipList', () => {
  it('renders nothing for an empty list', () => {
    const wrapper = mount(ChipList, { props: { items: [], label: 'Topics' } })
    expect(wrapper.find('ul').exists()).toBe(false)
  })

  it('labels the list', () => {
    const wrapper = mount(ChipList, { props: { items: ['AI', 'Chips'], label: 'Topics' } })
    expect(wrapper.get('ul').attributes('aria-label')).toBe('Topics')
    expect(wrapper.findAll('li').map((li) => li.text())).toEqual(['AI', 'Chips'])
  })
})
