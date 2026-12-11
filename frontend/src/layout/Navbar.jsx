import React from 'react'
import { Link } from 'react-router-dom'

const Navbar = ({handleLogout}) => {
  return (
     <header className="bg-white border-b border-slate-200 px-6 py-4 flex items-center justify-between">
        <span className="text-xl font-bold text-indigo-600">CMS-10Pearls</span>
        <nav className="flex items-center gap-6 text-sm font-medium text-slate-600">
          <button
            type="button"
            className="px-4 py-2 rounded-lg bg-slate-100 text-slate-800 hover:bg-slate-200 transition cursor-pointer"
            onClick={handleLogout}
          >
            Logout
          </button>
        </nav>
      </header>
  )
}

export default Navbar