import { config, RouterLinkStub } from '@vue/test-utils'

// Components link with <RouterLink>; tests that don't need navigation get a stub.
config.global.stubs = { RouterLink: RouterLinkStub }
