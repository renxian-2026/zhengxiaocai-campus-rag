import { defineStore } from 'pinia'

export const useAuthStore = defineStore('auth', {
  state: () => ({
    adminToken: localStorage.getItem('adminToken') || '',
    userToken: localStorage.getItem('userToken') || '',
    adminUser: JSON.parse(localStorage.getItem('adminUser') || 'null'),
    userUser: JSON.parse(localStorage.getItem('userUser') || 'null')
  }),
  actions: {
    setAdmin(token, user) {
      this.adminToken = token
      this.adminUser = user
      localStorage.setItem('adminToken', token)
      localStorage.setItem('adminUser', JSON.stringify(user))
    },
    setUser(token, user) {
      this.userToken = token
      this.userUser = user
      localStorage.setItem('userToken', token)
      localStorage.setItem('userUser', JSON.stringify(user))
    },
    logoutAdmin() {
      this.adminToken = ''
      this.adminUser = null
      localStorage.removeItem('adminToken')
      localStorage.removeItem('adminUser')
    },
    logoutUser() {
      this.userToken = ''
      this.userUser = null
      localStorage.removeItem('userToken')
      localStorage.removeItem('userUser')
    }
  }
})
